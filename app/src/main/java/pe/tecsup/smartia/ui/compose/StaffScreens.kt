package pe.tecsup.smartia.ui.compose

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import pe.tecsup.smartia.R
import java.util.Calendar

private typealias StaffApi = (String, String, JSONObject?) -> Any
private fun obj(vararg values: Pair<String, Any?>) = JSONObject().apply { values.forEach { (k,v) -> put(k,v ?: JSONObject.NULL) } }
private fun Any?.objects(): List<JSONObject> = (this as? JSONArray)?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } }.orEmpty()
private fun JSONObject.str(key: String, default: String = "") = if (isNull(key)) default else optString(key,default)
private fun JSONObject.active() = str("activo","1").lowercase() in listOf("1","true")
private fun JSONObject.person() = listOf(str("nombre"),str("apellidos")).filter { it.isNotBlank() }.joinToString(" ")
private fun JSONObject.section() = "${str("institucion")} · ${str("nivel")} ${str("grado")}.º ${str("letra")} (${str("anio")})"
private fun JSONObject.published() = str("publicada") in listOf("true","1")

@Composable private fun StaffCard(content: @Composable ColumnScope.() -> Unit) {
    SmartPanel(content = content)
}
@Composable private fun StaffTitle(t:String) { Text(t,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold) }
@Composable private fun StaffSub(t:String) { Text(t,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant) }
@Composable private fun StaffField(label:String,value:String,change:(String)->Unit, enabled:Boolean=true, numeric:Boolean=false, password:Boolean=false, multiline:Boolean=false) {
    OutlinedTextField(value,change,Modifier.fillMaxWidth(),label={Text(label)},enabled=enabled,singleLine=!multiline,minLines=if(multiline) 3 else 1,shape=MaterialTheme.shapes.medium,
        visualTransformation=if(password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions=KeyboardOptions(keyboardType=if(password) KeyboardType.Password else if(numeric) KeyboardType.Number else KeyboardType.Text))
}
@Composable private fun StaffButton(t:String,enabled:Boolean=true,action:()->Unit) { Button(onClick=action,enabled=enabled,modifier=Modifier.fillMaxWidth()){Text(t)} }
@Composable private fun StaffChoice(label:String,selected:String,options:List<Pair<String,String>>,enabled:Boolean=true,change:(String)->Unit) {
    var open by remember { mutableStateOf(false) }
    Column {
        StaffSub(label)
        Box {
            OutlinedButton(onClick={open=true},enabled=enabled,modifier=Modifier.fillMaxWidth()) { Text(options.firstOrNull{it.first==selected}?.second ?: "Selecciona $label") }
            DropdownMenu(expanded=open,onDismissRequest={open=false}) { options.forEach { (id,t) -> DropdownMenuItem(text={Text(t)},onClick={open=false;change(id)}) } }
        }
    }
}
private fun List<JSONObject>.choices(id:String, label:(JSONObject)->String) = map { it.str(id) to label(it) }.filter { it.first.isNotBlank() }
@Composable private fun StaffMetric(label:String,value:String) { SmartMetric(label, value) }
@Composable private fun StaffEmpty(rows:List<JSONObject>) { if(rows.isEmpty()) StaffSub("No hay registros disponibles.") }
@Composable private fun StaffConfirm(message:String,close:()->Unit,accept:()->Unit) { AlertDialog(onDismissRequest=close,title={Text("Confirmar operación")},text={Text(message)},confirmButton={TextButton(onClick=accept){Text("Confirmar")}},dismissButton={TextButton(onClick=close){Text("Cancelar")}}) }

/** Un único cliente autenticado; las consultas se ejecutan fuera del hilo principal. */
@Composable internal fun StaffScreen(name:String, admin:Boolean, theme:String, changeTheme:(String)->Unit, api:StaffApi,
    upload:(ByteArray,String)->Long, loadImage:(String)->ByteArray, logout:()->Unit) {
    var page by remember { mutableStateOf("Inicio") }
    var version by remember { mutableIntStateOf(0) }
    var data by remember { mutableStateOf<Map<String,Any>>(emptyMap()) }
    var target by remember { mutableStateOf<JSONObject?>(null) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf<Pair<String,()->Unit>?>(null) }
    var historyPage by remember { mutableIntStateOf(0) }
    var historyType by remember { mutableStateOf("") }
    var historySearch by remember { mutableStateOf("") }
    var historyFrom by remember { mutableStateOf("") }
    var historyTo by remember { mutableStateOf("") }
    var appliedSearch by remember { mutableStateOf("") }
    var appliedFrom by remember { mutableStateOf("") }
    var appliedTo by remember { mutableStateOf("") }
    fun historyQuery(): String = listOf("pagina" to historyPage.toString(), "tipo" to historyType,
        "filtro" to appliedSearch, "desde" to appliedFrom, "hasta" to appliedTo)
        .filter { it.second.isNotBlank() }.joinToString("&") { (k,v) -> "$k=${java.net.URLEncoder.encode(v, "UTF-8")}" }
    var search by remember { mutableStateOf("") }
    var schoolFilter by remember { mutableStateOf("") }
    var roleFilter by remember { mutableStateOf("") }
    val scope=rememberCoroutineScope()
    fun go(p:String,t:JSONObject?=null) { if(busy || (p==page && t==target))return; page=p;target=t;search="";historyPage=0;historyType="";historySearch="";historyFrom="";historyTo="";appliedSearch="";appliedFrom="";appliedTo="";err="";notice="";data=emptyMap() }
    fun reload(){version++}
    fun mutate(path:String,method:String,payload:JSONObject?,next:String?=null) {
        if(busy)return
        busy=true;err="";notice=""
        scope.launch {
            try {
                val r=withContext(Dispatchers.IO){api(path,method,payload)}
                busy=false
                if(next!=null)go(next)
                notice="Operación guardada."+(if(r is JSONObject && r.str("codigoInvitacion").isNotBlank()) " Código: ${r.str("codigoInvitacion")}" else "")
                reload()
            } catch(e:CancellationException){throw e} catch(e:Exception){err=e.message?:"No se pudo guardar."} finally {busy=false}
        }
    }
    fun ask(msg:String,action:()->Unit){confirm=msg to action}
    val sectionId=target?.optLong("idSeccion")?:0L
    val studentId=target?.optLong("idEstudiante")?:0L
    val evaluationId=target?.optLong("idEvaluacion")?:0L
    LaunchedEffect(page,version,sectionId,studentId,evaluationId,historyPage,historyType,appliedSearch,appliedFrom,appliedTo) {
        busy=true;err=""
        try {
            data=withContext(Dispatchers.IO) {
                val routes=when(page){
                    "Inicio" -> if(admin) mapOf("summary" to "/api/admin/resumen") else mapOf("sections" to "/api/escuela/docente/secciones","students" to "/api/escuela/docente/estudiantes")
                    "Secciones" -> mapOf("sections" to "/api/escuela/docente/secciones")
                    "Detalle sección" -> mapOf("requests" to "/api/escuela/docente/secciones/$sectionId/solicitudes","students" to "/api/escuela/docente/secciones/$sectionId/estudiantes")
                    "Estudiantes" -> mapOf("students" to "/api/escuela/docente/estudiantes")
                    "Ficha estudiante" -> mapOf("diagnosis" to "/api/escuela/docente/estudiantes/$studentId/diagnostico","history" to "/api/escuela/docente/estudiantes/$studentId/historial/pagina?${historyQuery()}")
                    "Evaluaciones" -> mapOf("evaluations" to "/api/evaluaciones/docente")
                    "Resultados" -> mapOf("results" to "/api/evaluaciones/docente/$evaluationId/resultados")
                    "Crear evaluación" -> mapOf("sections" to "/api/escuela/docente/secciones","areas" to "/api/areas")
                    "Colegios","Crear colegio","Editar colegio" -> mapOf("schools" to "/api/admin/instituciones")
                    "Aulas","Crear sección","Editar sección" -> mapOf("sections" to "/api/admin/secciones","schools" to "/api/admin/instituciones")
                    "Cuentas","Crear docente","Editar cuenta" -> mapOf("users" to "/api/admin/usuarios")
                    "Asignaciones","Asignar docente" -> mapOf("assignments" to "/api/admin/asignaciones","sections" to "/api/admin/secciones","teachers" to "/api/admin/docentes","areas" to "/api/admin/materias")
                    "Matrículas" -> mapOf("enrollments" to "/api/admin/matriculas")
                    "Contenido educativo" -> mapOf("catalog" to "/api/admin/contenido")
                    "Detalle práctica" -> mapOf("detail" to "/api/admin/contenido/${target?.optLong("idActividad") ?: 0L}")
                    "Crear práctica","Crear concurso" -> mapOf("catalog" to "/api/admin/contenido", "areas" to "/api/admin/materias")
                    "Concursos" -> mapOf("contests" to "/api/admin/concursos")
                    else -> emptyMap()
                }
                routes.mapValues{(_,path)->api(path,"GET",null)}
            }
        } catch(e:CancellationException){throw e} catch(e:Exception){err=e.message?:"No se pudo cargar."} finally {busy=false}
    }
    fun back(){go(when(page){"Detalle sección"->"Secciones";"Ficha estudiante"->"Estudiantes";"Resultados","Crear evaluación"->"Evaluaciones";"Crear colegio","Editar colegio"->"Colegios";"Crear sección","Editar sección"->"Aulas";"Crear docente","Editar cuenta"->"Cuentas";"Asignar docente"->"Asignaciones";"Crear práctica","Detalle práctica"->"Contenido educativo";"Crear concurso"->"Concursos";"Colegios","Aulas","Cuentas","Asignaciones","Matrículas","Contenido educativo","Concursos"->"Gestión";else->"Inicio"})}
    BackHandler { if(!busy) { if(page=="Inicio") ask("¿Cerrar sesión?"){logout()} else back() } }
    val tabs=if(admin)listOf("Inicio","Gestión","Perfil") else listOf("Inicio","Secciones","Estudiantes","Evaluaciones","Perfil")
    Scaffold(contentWindowInsets=WindowInsets(0,0,0,0),bottomBar={
        if(page in tabs) NavigationBar(containerColor=MaterialTheme.colorScheme.surface,windowInsets=WindowInsets(0,0,0,0)) { tabs.forEach { t -> NavigationBarItem(selected=t==page,onClick={go(t)},enabled=!busy,icon={when(t){"Inicio"->Icon(Icons.Filled.Home,null);"Perfil"->Icon(Icons.Filled.Person,null);else->ModuleIcon(t)}},label={Text(if(t=="Evaluaciones")"Pruebas" else if(t=="Estudiantes")"Alumnos" else t,maxLines=1,style=MaterialTheme.typography.labelSmall)},colors=smartNavColors()) } }
    }){inner->
        key(page,target,historyPage){
            val scroll=rememberScrollState()
            LaunchedEffect(err){if(err.isNotBlank())scroll.animateScrollTo(0)}
            Column(Modifier.fillMaxSize().padding(inner).verticalScroll(scroll).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    if(page !in tabs)SmartBack("‹ Volver", { back() }, !busy)
                    Text(if(page=="Inicio") if(admin)"Panel administrador" else "Panel docente" else page,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
                    if(page!="Perfil" && !page.startsWith("Crear") && !page.startsWith("Editar") && page!="Asignar docente") TextButton(onClick={reload()},enabled=!busy){Text("Actualizar")}
                }
                if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if(err.isNotBlank()) Text(err,color=MaterialTheme.colorScheme.error)
                if(notice.isNotBlank()) Text(notice,color=MaterialTheme.colorScheme.primary)
                if(page=="Inicio") {
                    SmartPanel(true) { SmartHeading("Hola, $name", if(admin) "GESTIÓN INSTITUCIONAL" else "SEGUIMIENTO ACADÉMICO", if(admin) "Organiza colegios, aulas y contenido." else "Gestiona tus aulas y evaluaciones.") }; StaffTitle("Resumen general")
                    if(admin){val s=data["summary"] as? JSONObject; listOf("instituciones" to "Colegios","secciones" to "Secciones","docentes" to "Docentes","estudiantes" to "Estudiantes").chunked(2).forEach{pair->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){pair.forEach{(k,l)->Box(Modifier.weight(1f)){StaffMetric(l,s?.str(k,"—")?:"—")}}}};StaffMetric("Solicitudes pendientes",s?.str("solicitudesPendientes","—")?:"—");StaffButton("Abrir gestión",!busy){go("Gestión")}}
                    else {StaffMetric("Secciones asignadas",if(busy)"—" else data["sections"].objects().size.toString());StaffMetric("Estudiantes asignados",if(busy)"—" else data["students"].objects().size.toString());StaffButton("Crear evaluación",!busy){go("Crear evaluación")};StaffButton("Solicitudes y matrículas",!busy){go("Secciones")}}
                } else if(page=="Perfil") {
                    StaffCard{StaffTitle(name);StaffSub(if(admin)"Administrador" else "Docente")}
                    StaffTitle("Apariencia");listOf("system" to "Sistema","claro" to "Claro","oscuro" to "Oscuro").forEach{(v,t)->OutlinedButton(onClick={changeTheme(v)},modifier=Modifier.fillMaxWidth()){Text((if(theme==v)"✓ " else "")+t)}}
                    OutlinedButton(onClick={ask("¿Cerrar sesión?"){logout()}},enabled=!busy,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.outlinedButtonColors(contentColor=MaterialTheme.colorScheme.error)){Text("Cerrar sesión")}
                } else if(page=="Gestión") {
                    listOf("Organización" to listOf(Triple("Colegios","Instituciones y estado de registro","Colegios"),Triple("Secciones","Aulas y códigos de invitación","Aulas")),"Personas" to listOf(Triple("Docentes","Cuentas y asignaciones","Cuentas"),Triple("Estudiantes","Cuentas y matrículas","Cuentas"),Triple("Asignaciones","Relacionar docentes con aulas y materias","Asignaciones"),Triple("Matrículas","Consultar alumnos matriculados","Matrículas")),"Aprendizaje" to listOf(Triple("Contenido educativo","Prácticas generales","Contenido educativo"),Triple("Concursos","Desafíos públicos y participaciones","Concursos"))).forEach{(heading,items)->StaffTitle(heading);items.forEach{(label,desc,dest)->Card(onClick={if(dest=="Cuentas")roleFilter=if(label=="Docentes")"DOCENTE" else "ESTUDIANTE";if(dest=="Aulas")schoolFilter="";go(dest)},enabled=!busy,modifier=Modifier.fillMaxWidth()){Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically){IconTile(label);Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){Text(label,fontWeight=FontWeight.Bold);StaffSub(desc)};Text("›",style=MaterialTheme.typography.titleLarge,color=MaterialTheme.colorScheme.primary)}}}}
                } else if(page=="Secciones") {
                    val rows=data["sections"].objects();StaffEmpty(rows);rows.forEach{s->StaffCard{StaffTitle(s.section());StaffSub(s.str("materias"));Text("Código: ${s.str("codigoInvitacion","—")}");StaffSub("${s.str("pendientes","0")} pendientes · ${s.str("matriculados","0")} matriculados");StaffButton("Alumnos y solicitudes",!busy){go("Detalle sección",s)}}}
                } else if(page=="Detalle sección") {
                    target?.let{StaffCard{StaffTitle(it.section());Text("Código: ${it.str("codigoInvitacion","—")}")}}
                    StaffTitle("Solicitudes");val requests=data["requests"].objects();StaffEmpty(requests)
                    requests.forEach{r->StaffCard{Text(r.person(),fontWeight=FontWeight.Bold);StaffSub(r.str("estado"));if(r.str("estado")=="PENDIENTE")Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf(true,false).forEach{approve->OutlinedButton(onClick={ask(if(approve)"¿Aprobar la matrícula?" else "¿Rechazar la solicitud?"){mutate("/api/escuela/docente/solicitudes/${r.optLong("idSolicitud")}/resolver","POST",obj("aprobar" to approve))}},enabled=!busy){Text(if(approve)"Aprobar" else "Rechazar")}}}}}
                    StaffTitle("Matriculados");val students=data["students"].objects();StaffEmpty(students);students.forEach{StaffCard{Text(it.person());StaffButton("Ver ficha",!busy){go("Ficha estudiante",it)}}}
                } else if(page=="Estudiantes") {
                    StaffField("Buscar estudiante",search,{search=it});val rows=data["students"].objects().filter{it.person().contains(search,true)};StaffEmpty(rows);rows.forEach{r->StaffCard{StaffTitle(r.person());StaffButton("Ver ficha académica",!busy){go("Ficha estudiante",r)}}}
                } else if(page=="Ficha estudiante") {
                    StaffTitle(target?.person().orEmpty());val diagnosis=data["diagnosis"] as? JSONObject
                    listOf("areas" to "Por materia","temas" to "Por tema").forEach{(k,t)->StaffTitle(t);val rows=diagnosis?.optJSONArray(k).objects();StaffEmpty(rows);rows.forEach{r->StaffCard{Text(r.str(if(k=="areas")"area" else "tema"));val p=r.optDouble("porcentajeAciertos",0.0);Text("$p %");SmartProgress((p/100).toFloat())}}}
                    StaffTitle("Historial de resultados")
                    StaffField("Nombre de actividad o evaluación",historySearch,{historySearch=it.take(120)},!busy)
                    val context = LocalContext.current
                    fun chooseDate(value: String, set: (String) -> Unit) {
                        val d = runCatching { java.time.LocalDate.parse(value) }.getOrElse { java.time.LocalDate.now() }
                        android.app.DatePickerDialog(context, { _, y, m, day -> set(java.time.LocalDate.of(y,m+1,day).toString()) }, d.year,d.monthValue-1,d.dayOfMonth).show()
                    }
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick={chooseDate(historyFrom){historyFrom=it}},enabled=!busy,modifier=Modifier.weight(1f)){Text("Desde: ${historyFrom.ifBlank{"—"}}")}
                        OutlinedButton(onClick={chooseDate(historyTo){historyTo=it}},enabled=!busy,modifier=Modifier.weight(1f)){Text("Hasta: ${historyTo.ifBlank{"—"}}")}
                    }
                    val datesValid=historyFrom.isBlank()||historyTo.isBlank()||historyFrom<=historyTo
                    if(!datesValid)Text("La fecha inicial debe ser anterior o igual a la final.",color=MaterialTheme.colorScheme.error)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        Button(onClick={appliedSearch=historySearch.trim();appliedFrom=historyFrom;appliedTo=historyTo;historyPage=0},enabled=!busy&&datesValid,modifier=Modifier.weight(1f)){Text("Aplicar filtros")}
                        OutlinedButton(onClick={historySearch="";historyFrom="";historyTo="";appliedSearch="";appliedFrom="";appliedTo="";historyType="";historyPage=0},enabled=!busy,modifier=Modifier.weight(1f)){Text("Limpiar")}
                    }
                    StaffChoice("Tipo",historyType,listOf("" to "Todos","PRACTICA" to "Prácticas","CONCURSO" to "Concursos","EVALUACION" to "Evaluaciones"),!busy){historyType=it;historyPage=0};val h=data["history"] as? JSONObject;val rows=h?.optJSONArray("filas").objects();StaffSub("${h?.optInt("total")?:0} registros");StaffEmpty(rows);rows.forEach{r->StaffCard{Text(r.str("actividad"),fontWeight=FontWeight.Bold);StaffSub("${r.str("tipo")} · ${r.str("puntaje")} puntos");StaffSub(smartDate(r.str("fechaFinalizacion")))}};Row{TextButton(onClick={historyPage--},enabled=!busy&&historyPage>0){Text("Anterior")};TextButton(onClick={historyPage++},enabled=!busy&&(historyPage+1)*5<(h?.optInt("total")?:0)){Text("Siguiente")}}
                } else if(page=="Evaluaciones") {
                    StaffButton("+ Crear evaluación",!busy){go("Crear evaluación")};StaffField("Buscar evaluación",search,{search=it});val rows=data["evaluations"].objects().filter{it.str("titulo").contains(search,true)};StaffEmpty(rows);rows.forEach{r->StaffCard{StaffTitle(r.str("titulo"));StaffSub(if(r.published())"Publicada" else "Retirada");StaffSub("${r.str("entregas","0")} entregas · ${r.str("area")}");StaffButton("Resultados",!busy){go("Resultados",r)};OutlinedButton(onClick={ask(if(r.published())"¿Retirar evaluación?" else "¿Volver a publicar?"){mutate("/api/evaluaciones/docente/${r.optLong("idEvaluacion")}/publicacion","PUT",obj("publicada" to !r.published()))}},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(if(r.published())"Retirar publicación" else "Publicar")}}}
                } else if(page=="Resultados") {
                    StaffTitle(target?.str("titulo").orEmpty());val raw=data["results"];val rows=if(raw is JSONObject)raw.optJSONArray("resultados").objects().ifEmpty{raw.optJSONArray("estudiantes").objects()} else raw.objects();if(!busy&&rows.isEmpty())StaffSub("Todavía no hay entregas registradas para esta evaluación.");rows.forEach{r->StaffCard{Text(r.person(),fontWeight=FontWeight.Bold);Text("${r.str("puntaje")} / ${r.str("maximo")} puntos");StaffSub(r.str("fecha").replace('T',' ').take(16))}}
                } else if(page=="Crear evaluación") {
                    EvaluationBuilder(data["sections"].objects(),data["areas"].objects(),busy,upload,loadImage){payload->ask("¿Publicar la evaluación para los estudiantes de esta sección?"){mutate("/api/evaluaciones/docente/formulario","POST",payload,"Evaluaciones")}}
                } else if(page in listOf("Editar colegio","Editar sección","Editar cuenta")) {
                    target?.let { row -> AdminEdit(page,row,busy){path,payload,next->ask("¿Guardar los cambios?"){mutate(path,"PUT",payload,next)}} }
                } else if(page in listOf("Crear colegio","Crear sección","Crear docente","Asignar docente")) {
                    AdminCreate(page,data,busy,schoolFilter){path,payload,next->mutate(path,"POST",payload,next)}
                } else if(page=="Crear práctica"||page=="Crear concurso") {
                    ContentBuilder(page=="Crear concurso",data,busy,api){payload->ask("¿Publicar para todos los estudiantes?"){mutate(if(page=="Crear concurso")"/api/admin/concursos" else "/api/admin/contenido","POST",payload,if(page=="Crear concurso")"Concursos" else "Contenido educativo")}}
                } else if(page=="Detalle práctica") {
                    val detail=data["detail"] as? JSONObject
                    if(detail!=null){StaffTitle(detail.str("titulo"));if(detail.str("lectura").isNotBlank())StaffCard{Text(detail.str("lectura"))};detail.optJSONArray("preguntas").objects().forEach{q->StaffCard{Text(academicText(q.str("enunciado")),fontWeight=FontWeight.Bold);StaffSub("${q.str("puntos")} puntos");q.optJSONArray("opciones").objects().forEach{o->Text((if(o.str("correcta") in listOf("1","true"))"✓ " else "")+o.str("texto"))};StaffSub(q.str("explicacion"))}}}
                } else if(page in listOf("Colegios","Aulas","Cuentas","Asignaciones","Matrículas","Contenido educativo","Concursos")) {
                    val create=mapOf("Colegios" to "Crear colegio","Aulas" to "Crear sección","Cuentas" to "Crear docente","Asignaciones" to "Asignar docente","Contenido educativo" to "Crear práctica","Concursos" to "Crear concurso")[page]
                    if(create!=null && !(page=="Cuentas"&&roleFilter=="ESTUDIANTE"))StaffButton("+ $create",!busy){go(create)}
                    if(page=="Aulas")StaffChoice("Colegio",schoolFilter,listOf("" to "Todos los colegios")+data["schools"].objects().choices("idInstitucion"){it.str("nombre")},!busy){schoolFilter=it}
                    if(page=="Cuentas")StaffChoice("Tipo de cuenta",roleFilter,listOf("" to "Todas","DOCENTE" to "Docentes","ESTUDIANTE" to "Estudiantes","ADMIN" to "Administrador"),!busy){roleFilter=it}
                    StaffField("Buscar",search,{search=it})
                    val rows=when(page){"Colegios"->data["schools"].objects();"Aulas"->data["sections"].objects();"Cuentas"->data["users"].objects();"Asignaciones"->data["assignments"].objects();"Matrículas"->data["enrollments"].objects();"Contenido educativo"->(data["catalog"] as? JSONObject)?.optJSONArray("actividades").objects();else->data["contests"].objects()}.filter{it.toString().contains(search,true)&&(page!="Aulas"||schoolFilter.isBlank()||it.str("idInstitucion")==schoolFilter)&&(page!="Cuentas"||roleFilter.isBlank()||it.str("rol")==roleFilter)}
                    StaffEmpty(rows);rows.forEach{r->StaffCard{
                        when(page){
                            "Colegios"->{StaffTitle(r.str("nombre"));StaffSub("${r.str("codigo")} · ${if(r.active())"Activo" else "Inactivo"}");StaffButton("Ver secciones",!busy){schoolFilter=r.str("idInstitucion");go("Aulas")};OutlinedButton(onClick={go("Editar colegio",r)},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text("Editar colegio")}}
                            "Aulas"->{StaffTitle(r.section());StaffSub("Código: ${r.str("codigoInvitacion")}");StaffSub(if(r.active())"Activa" else "Inactiva");StaffButton("Editar sección",!busy){go("Editar sección",r)}}
                            "Cuentas"->{StaffTitle(r.person());StaffSub("${r.str("rol")} · ${r.str("correo")}");StaffSub(if(r.active())"Activa" else "Inactiva");if(r.str("rol")!="ADMIN")StaffButton("Editar cuenta",!busy){go("Editar cuenta",r)}}
                            "Asignaciones"->{StaffTitle(r.str("docente"));StaffSub(r.section());Text(r.str("materia"));OutlinedButton(onClick={ask("¿Retirar esta asignación docente?"){mutate("/api/admin/asignaciones","DELETE",obj("idDocente" to r.optLong("idDocente"),"idSeccion" to r.optLong("idSeccion"),"idArea" to r.optLong("idArea")))}},enabled=!busy){Text("Retirar asignación")}}
                            "Matrículas"->{StaffTitle(r.str("alumno"));StaffSub(r.section());OutlinedButton(onClick={ask("¿Dar de baja esta matrícula? Se conserva el historial."){mutate("/api/admin/matriculas/${r.optLong("idMatricula")}","DELETE",null)}},enabled=!busy){Text("Dar de baja")}}
                            else->{StaffTitle(r.str("titulo"));StaffSub("${r.str("area")} · ${r.str("preguntas")} preguntas");if(page=="Concursos")StaffSub("${r.str("estado")} · ${r.str("finalizados","0")} intentos finalizados") else {StaffSub(if(r.published())"Publicada" else "No publicada");StaffButton("Ver preguntas",!busy){go("Detalle práctica",r)}}}
                        }
                    }}
                    if(page=="Contenido educativo"||page=="Concursos")StaffSub("Las preguntas publicadas se conservan para proteger el historial.")
                }
            }
        }
    }
    confirm?.let{(msg,action)->StaffConfirm(msg,{confirm=null},{confirm=null;action()})}
}

private fun reparto20(n:Int,i:Int):Int = if(n==0) 0 else 20/n+if(i<20%n) 1 else 0
@Composable private fun PuntajeStaff(manual:Boolean,total:Int,enabled:Boolean,onChange:(Boolean)->Unit){
    StaffCard { Row(verticalAlignment=Alignment.CenterVertically){Checkbox(manual,onChange,enabled=enabled);Text("Asignar puntos manualmente")}
        Text("Total: $total / 20 · "+when{total==20->"Puntaje completo";total<20->"Faltan ${20-total} puntos";else->"Excede por ${total-20} puntos"},color=if(total==20)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
    }
}

private data class DraftQuestion(val id:Int,val text:String="",val points:String="10",val options:List<String> = listOf("",""),val correct:Int=-1,val imageId:Long?=null)
@Composable private fun EvaluationRule(title: String, description: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            StaffSub(description)
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable private fun EvaluationBuilder(sections:List<JSONObject>,areas:List<JSONObject>,busy:Boolean,upload:(ByteArray,String)->Long,loadImage:(String)->ByteArray,submit:(JSONObject)->Unit) {
    var section by remember{mutableStateOf("")};var area by remember{mutableStateOf("")};var title by remember{mutableStateOf("")};var description by remember{mutableStateOf("")}
    var duration by remember{mutableStateOf("")};var perQuestion by remember{mutableStateOf("")};var penalize by remember{mutableStateOf(false)};var reading by remember{mutableStateOf("")}
    var limitTotal by remember { mutableStateOf(false) }
    var limitQuestion by remember { mutableStateOf(false) }
    val totalMinutes = if (limitTotal) duration.toIntOrNull() else null
    val questionSeconds = if (limitQuestion) perQuestion.toIntOrNull() else null
    var manual by remember{mutableStateOf(false)};var questions by remember{mutableStateOf(listOf(DraftQuestion(1)))};var nextId by remember{mutableIntStateOf(2)};var expanded by remember{mutableIntStateOf(1)}
    var preview by remember{mutableStateOf(false)};var uploading by remember{mutableStateOf(false)};var uploadTarget by remember{mutableIntStateOf(0)};var imageError by remember{mutableStateOf("")};var readingImage by remember{mutableStateOf<Long?>(null)}
    val context=LocalContext.current;val scope=rememberCoroutineScope();val locked=busy||uploading
    fun edit(id:Int,fn:(DraftQuestion)->DraftQuestion){questions=questions.map{if(it.id==id)fn(it) else it}}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->
        if(uri!=null){ val target=uploadTarget;uploading=true;imageError="";scope.launch{
            try {val id=withContext(Dispatchers.IO){val mime=context.contentResolver.getType(uri).orEmpty();require(mime in listOf("image/png","image/jpeg","image/webp")){"Usa PNG, JPEG o WebP."};val bytes=context.contentResolver.openInputStream(uri)?.use{stream->val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192);while(true){val n=stream.read(buffer);if(n<0)break;out.write(buffer,0,n);require(out.size()<=2_000_000){"Imagen superior a 2 MB."}};out.toByteArray()}?:error("No se pudo leer la imagen.");upload(bytes,mime)};if(target==0)readingImage=id else edit(target){it.copy(imageId=id)}}catch(e:CancellationException){throw e}catch(e:Exception){imageError=e.message?:"No se pudo subir la imagen."}finally{uploading=false}
        }}
    }
    val selectedSection=sections.firstOrNull{it.str("idSeccion")==section}
    val allowed=selectedSection?.str("materias")?.split(',')?.map{it.trim()}.orEmpty()
    val possibleAreas=areas.filter{a->allowed.any{it.equals(a.str("nombre"),true)}}
    val isReading=possibleAreas.any{it.str("idArea")==area&&(it.str("codigo")=="LECT"||it.str("nombre").contains("lect",true))}
    StaffCard{
        StaffTitle("1. Datos de la evaluación");StaffChoice("Sección",section,sections.choices("idSeccion"){it.section()},!locked){section=it;area=""}
        StaffChoice("Materia",area,possibleAreas.choices("idArea"){it.str("nombre")},!locked){area=it}
        StaffField("Título",title,{title=it},!locked);StaffField("Descripción (opcional)",description,{description=it},!locked,multiline=true)
    }
    StaffCard{
        StaffTitle("2. Reglas de evaluación")
        StaffSub("Activa solo las condiciones que necesites.")
        EvaluationRule("Límite de tiempo total", "Duración máxima de toda la prueba.", limitTotal, !locked) {
            limitTotal = it
            if (it && duration.isBlank()) duration = "10"
        }
        if (limitTotal) {
            StaffField("Duración (minutos)", duration, { duration = it.filter(Char::isDigit).take(3) }, !locked, numeric = true)
            if (totalMinutes !in 1..180) Text("Ingresa entre 1 y 180 minutos.", color = MaterialTheme.colorScheme.error)
            StaffSub("Al vencer el tiempo total se finaliza la evaluación.")
        } else StaffSub("Sin límite de duración total.")
        HorizontalDivider()
        EvaluationRule("Tiempo por pregunta", "Controla cuánto tiempo hay para responder cada pregunta.", limitQuestion, !locked) {
            limitQuestion = it
            if (it && perQuestion.isBlank()) perQuestion = "60"
        }
        if (limitQuestion) {
            StaffField("Tiempo por pregunta (segundos)", perQuestion, { perQuestion = it.filter(Char::isDigit).take(3) }, !locked, numeric = true)
            if (questionSeconds !in 10..600) Text("Ingresa entre 10 y 600 segundos.", color = MaterialTheme.colorScheme.error)
            StaffSub("Al vencer, la pregunta recibe 0 puntos y se avanza a la siguiente.")
        } else StaffSub("Sin límite individual por pregunta.")
        HorizontalDivider()
        EvaluationRule("Penalización por salir", "Control de salida de la aplicación.", penalize, !locked) { penalize = it }
        StaffSub(if (penalize) "La pregunta activa recibe 0 puntos. No se cancela toda la prueba." else "Salir no penaliza la respuesta. Los cronómetros activos siguen avanzando.")
        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Resumen de condiciones", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text("Duración total: " + if (!limitTotal) "Sin límite" else if (totalMinutes in 1..180) "$totalMinutes min" else "Por corregir")
                Text("Por pregunta: " + if (!limitQuestion) "Sin límite" else if (questionSeconds in 10..600) "$questionSeconds s" else "Por corregir")
                Text("Penalización por salir: " + if (penalize) "Activada" else "Desactivada")
            }
        }
        if(isReading){StaffField("Texto de lectura",reading,{reading=it},!locked,multiline=true);OutlinedButton(onClick={uploadTarget=0;picker.launch("image/*")},enabled=!locked){Text(if(readingImage==null)"Adjuntar imagen de lectura" else "Cambiar imagen de lectura")};if(readingImage!=null){StaffImage(readingImage!!,loadImage);TextButton(onClick={readingImage=null},enabled=!locked){Text("Quitar imagen")}}}
    }
    val total=questions.mapIndexed{i,q->if(manual)q.points.toIntOrNull()?:0 else reparto20(questions.size,i)}.sum()
    StaffTitle("3. Preguntas (${questions.size})")
    PuntajeStaff(manual,total,!locked){v->questions=questions.mapIndexed{i,q->q.copy(points=(if(manual)q.points.toIntOrNull()?:0 else reparto20(questions.size,i)).toString())};manual=v}
    if(uploading)LinearProgressIndicator(Modifier.fillMaxWidth());if(imageError.isNotBlank())Text(imageError,color=MaterialTheme.colorScheme.error)
    questions.forEachIndexed{index,q->key(q.id){StaffCard{
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){TextButton(onClick={expanded=if(expanded==q.id)-1 else q.id},enabled=!locked,modifier=Modifier.weight(1f)){Text("Pregunta ${index+1} · ${if(q.text.isBlank())"Sin completar" else q.text.take(36)}")};TextButton(onClick={questions=questions.filter{it.id!=q.id}},enabled=!locked&&questions.size>1){Text("Quitar")}}
        if(expanded==q.id){StaffField("Enunciado",q.text,{v->edit(q.id){it.copy(text=v)}},!locked,multiline=true)
            OutlinedButton(onClick={uploadTarget=q.id;picker.launch("image/*")},enabled=!locked){Text(if(q.imageId==null)"Adjuntar imagen (opcional)" else "Cambiar imagen adjunta")};if(q.imageId!=null){StaffImage(q.imageId,loadImage);TextButton(onClick={edit(q.id){it.copy(imageId=null)}},enabled=!locked){Text("Quitar imagen")}}
            StaffField("Puntos",if(manual)q.points else reparto20(questions.size,index).toString(),{v->edit(q.id){it.copy(points=v.filter(Char::isDigit).take(2))}},!locked&&manual,numeric=true);StaffSub("Marca el círculo de la respuesta correcta.")
            q.options.forEachIndexed{i,v->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(q.correct==i,{edit(q.id){it.copy(correct=i)}},enabled=!locked);OutlinedTextField(v,{s->edit(q.id){it.copy(options=it.options.mapIndexed{j,a->if(j==i)s else a})}},Modifier.weight(1f),label={Text("Opción ${i+1}")},enabled=!locked);if(q.options.size>2)TextButton(onClick={edit(q.id){it.copy(options=it.options.filterIndexed{j,_->j!=i},correct=when{it.correct==i->-1;it.correct>i->it.correct-1;else->it.correct})}},enabled=!locked){Text("×")}}}
            OutlinedButton(onClick={edit(q.id){it.copy(options=it.options+"")}},enabled=!locked&&q.options.size<8,modifier=Modifier.fillMaxWidth()){Text("+ Agregar opción")}
        }
    }}}
    OutlinedButton(onClick={questions=questions+DraftQuestion(nextId);expanded=nextId;nextId++},enabled=!locked&&questions.size<20,modifier=Modifier.fillMaxWidth()){Text("+ Agregar pregunta")}
    val problems = buildList<String> {
        if (section.toLongOrNull() == null) add("Selecciona una sección.")
        if (area.toLongOrNull() == null) add("Selecciona una materia.")
        if (title.trim().length !in 4..180) add("Escribe un título de 4 a 180 caracteres.")
        if (description.length > 3000) add("La descripción admite hasta 3000 caracteres.")
        if (limitTotal && totalMinutes !in 1..180) add("Duración total: debe estar entre 1 y 180 minutos.")
        if (limitQuestion && questionSeconds !in 10..600) add("Tiempo por pregunta: debe estar entre 10 y 600 segundos.")
        if (total != 20) add("El puntaje total debe ser 20 (actual: $total).")
        questions.forEachIndexed { index, q ->
            val prefix = "Pregunta ${index + 1}: "
            if (q.text.isBlank()) add(prefix + "escribe el enunciado.")
            if (manual && q.points.toIntOrNull() !in 1..20) add(prefix + "asigna entre 1 y 20 puntos.")
            if (q.correct !in q.options.indices) add(prefix + "marca la respuesta correcta.")
            if (q.options.any { it.isBlank() }) add(prefix + "completa todas las alternativas.")
            val nonBlank = q.options.map { it.trim().lowercase() }.filter { it.isNotBlank() }
            if (nonBlank.distinct().size != nonBlank.size) add(prefix + "las alternativas no pueden repetirse.")
        }
    }
    val valid = problems.isEmpty()
    OutlinedButton(onClick={preview=true},enabled=!locked,modifier=Modifier.fillMaxWidth()){Text("Vista previa")}
    if (!valid) StaffCard {
        StaffTitle("Antes de publicar")
        problems.forEach { problem -> Text("• $problem", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
    }
    StaffButton("Publicar evaluación oficial",!locked&&valid){submit(obj("idSeccion" to section.toLong(),"idArea" to area.toLong(),"titulo" to title.trim(),"descripcion" to description.trim(),"duracionMinutos" to totalMinutes,"tiempoPreguntaSegundos" to questionSeconds,"accionVencimiento" to "AVANZAR","segundosLectura" to null,"restriccionSalida" to if(penalize)"PENALIZAR" else "NINGUNA","lectura" to if(isReading)reading else "","idImagenLectura" to if(isReading)readingImage else null,"preguntasBanco" to JSONArray(),"preguntas" to JSONArray(questions.mapIndexed{i,q->obj("enunciado" to q.text.trim(),"puntos" to if(manual)q.points.toInt() else reparto20(questions.size,i),"idImagen" to q.imageId,"opciones" to JSONArray(q.options.mapIndexed{j,o->obj("texto" to o.trim(),"correcta" to (j==q.correct))}))}))) }
    if(preview)AlertDialog(onDismissRequest={preview=false},title={Text(title.ifBlank{"Vista previa"})},text={Column(Modifier.heightIn(max=460.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){Text(description);Text("Duración: " + if (!limitTotal) "Sin límite" else if (totalMinutes in 1..180) "$totalMinutes min" else "Por corregir");Text("Por pregunta: " + if (!limitQuestion) "Sin límite" else if (questionSeconds in 10..600) "$questionSeconds s" else "Por corregir");Text("Penalización por salir: " + if(penalize) "Activada" else "Desactivada");if(isReading){if(reading.isNotBlank())Text(reading);readingImage?.let{StaffImage(it,loadImage)}};questions.forEachIndexed{i,q->Text("${i+1}. ${q.text}",fontWeight=FontWeight.Bold);if(q.imageId!=null)StaffImage(q.imageId,loadImage);q.options.forEachIndexed{j,o->Text("${'A'+j}. $o${if(j==q.correct) " · Correcta" else ""}")}}}},confirmButton={TextButton(onClick={preview=false}){Text("Cerrar")}})
}

@Composable private fun AdminCreate(page:String,data:Map<String,Any>,busy:Boolean,initialSchool:String,submit:(String,JSONObject,String)->Unit){
    var name by remember{mutableStateOf("")};var code by remember{mutableStateOf("")};var last by remember{mutableStateOf("")};var email by remember{mutableStateOf("")};var password by remember{mutableStateOf("")};var school by remember{mutableStateOf(initialSchool)};var level by remember{mutableStateOf("PRIMARIA")};var grade by remember{mutableStateOf("1")};var letter by remember{mutableStateOf("A")};var year by remember{mutableStateOf(Calendar.getInstance().get(Calendar.YEAR).toString())};var teacher by remember{mutableStateOf("")};var section by remember{mutableStateOf("")};var area by remember{mutableStateOf("")}
    StaffCard{when(page){
        "Crear colegio"->{StaffField("Código",code,{code=it.uppercase()},!busy);StaffField("Nombre del colegio",name,{name=it},!busy);StaffButton("Registrar colegio",!busy&&code.matches(Regex("[A-Z0-9_-]{2,24}"))&&name.isNotBlank()){submit("/api/admin/instituciones",obj("codigo" to code,"nombre" to name.trim()),"Colegios")}}
        "Crear sección"->{
            val schools=data["schools"].objects().filter{it.active()}
            val selected=schools.any{it.str("idInstitucion")==school}
            val duplicate=data["sections"].objects().any{it.str("idInstitucion")==school&&it.str("nivel")==level&&it.str("grado")==grade&&it.str("letra").equals(letter.trim(),true)&&it.str("anio")==year}
            StaffChoice("Colegio",school,schools.choices("idInstitucion"){it.str("nombre")},!busy){school=it}
            if(!busy&&schools.isEmpty())StaffSub("No hay colegios activos. Registra o activa uno primero.")
            StaffChoice("Nivel",level,listOf("PRIMARIA" to "Primaria","SECUNDARIA" to "Secundaria"),!busy){level=it;grade="1"}
            StaffChoice("Grado",grade,(1..if(level=="PRIMARIA")6 else 5).map{it.toString() to "$it.º"},!busy){grade=it}
            StaffField("Letra de la sección",letter,{letter=it.uppercase().take(10)},!busy)
            StaffField("Año escolar",year,{year=it.filter(Char::isDigit).take(4)},!busy,numeric=true)
            if(duplicate)Text("Ya existe esta sección en el colegio y año elegidos. Cambia la letra, grado o año.",color=MaterialTheme.colorScheme.error)
            if(!selected)StaffSub("Selecciona un colegio activo para continuar.")
            StaffSub("Se generará un código de invitación automáticamente.")
            StaffButton("Registrar sección",!busy&&selected&&!duplicate&&letter.isNotBlank()&&year.toIntOrNull() in 2020..2100){submit("/api/admin/secciones",obj("idInstitucion" to school.toLong(),"nivel" to level,"grado" to grade.toInt(),"letra" to letter.trim(),"anio" to year.toInt()),"Aulas")}
        }
        "Crear docente"->{StaffField("Nombre",name,{name=it},!busy);StaffField("Apellidos",last,{last=it},!busy);StaffField("Correo",email,{email=it},!busy);StaffField("Contraseña inicial (10–72 bytes)",password,{password=it},!busy,password=true);StaffSub("La cuenta docente se puede asignar a una sección después de crearla.");StaffButton("Registrar docente",!busy&&name.isNotBlank()&&last.isNotBlank()&&android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()&&password.toByteArray().size in 10..72){submit("/api/admin/usuarios",obj("nombre" to name.trim(),"apellidos" to last.trim(),"correo" to email.trim(),"password" to password,"rol" to "DOCENTE","asignaciones" to JSONArray()),"Cuentas")}}
        "Asignar docente"->{StaffChoice("Docente",teacher,data["teachers"].objects().choices("idDocente"){it.person()},!busy){teacher=it};StaffChoice("Sección",section,data["sections"].objects().filter{it.active()}.choices("idSeccion"){it.section()},!busy){section=it};StaffChoice("Materia",area,data["areas"].objects().choices("idArea"){it.str("nombre")},!busy){area=it};StaffButton("Guardar asignación",!busy&&listOf(teacher,section,area).all{it.toLongOrNull()!=null}){submit("/api/admin/asignaciones",obj("idDocente" to teacher.toLong(),"idSeccion" to section.toLong(),"idArea" to area.toLong()),"Asignaciones")}}
    }}
}

@Composable private fun AdminEdit(page:String,row:JSONObject,busy:Boolean,submit:(String,JSONObject,String)->Unit){
    var name by remember{mutableStateOf(row.str("nombre"))};var code by remember{mutableStateOf(row.str("codigo"))};var last by remember{mutableStateOf(row.str("apellidos"))};var email by remember{mutableStateOf(row.str("correo"))};var level by remember{mutableStateOf(row.str("nivel","PRIMARIA"))};var grade by remember{mutableStateOf(row.str("grado","1"))};var letter by remember{mutableStateOf(row.str("letra","A"))};var active by remember{mutableStateOf(row.active())}
    StaffCard{
        when(page){
            "Editar colegio"->{StaffField("Código",code,{code=it.uppercase()},!busy);StaffField("Nombre",name,{name=it},!busy)}
            "Editar sección"->{StaffSub(row.section());StaffChoice("Nivel",level,listOf("PRIMARIA" to "Primaria","SECUNDARIA" to "Secundaria"),!busy){level=it;grade="1"};StaffChoice("Grado",grade,(1..if(level=="PRIMARIA")6 else 5).map{it.toString() to "$it.º"},!busy){grade=it};StaffField("Letra",letter,{letter=it.uppercase()},!busy);StaffSub("Se conserva el colegio y año originales.")}
            else->{StaffField("Nombre",name,{name=it},!busy);StaffField("Apellidos",last,{last=it},!busy);StaffField("Correo",email,{email=it},!busy)}
        }
        Row(verticalAlignment=Alignment.CenterVertically){Checkbox(active,{active=it},enabled=!busy);Text("Activo")}
        val valid=when(page){"Editar colegio"->name.isNotBlank()&&code.matches(Regex("[A-Z0-9_-]{2,24}"));"Editar sección"->letter.isNotBlank()&&grade.toIntOrNull() in 1..if(level=="PRIMARIA")6 else 5;else->name.isNotBlank()&&last.isNotBlank()&&android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()}
        StaffButton("Guardar cambios",!busy&&valid){when(page){
            "Editar colegio"->submit("/api/admin/instituciones/${row.optLong("idInstitucion")}",obj("codigo" to code,"nombre" to name.trim(),"activo" to active),"Colegios")
            "Editar sección"->submit("/api/admin/secciones/${row.optLong("idSeccion")}",obj("idInstitucion" to row.optLong("idInstitucion"),"nivel" to level,"grado" to grade.toInt(),"letra" to letter,"anio" to row.optInt("anio"),"activo" to active),"Aulas")
            else->submit("/api/admin/usuarios/${row.optLong("idUsuario")}",obj("nombre" to name.trim(),"apellidos" to last.trim(),"correo" to email.trim(),"activo" to active),"Cuentas")
        }}
    }
}

@Composable private fun StaffImage(id:Long,load:(String)->ByteArray){
    var bitmap by remember(id){mutableStateOf<android.graphics.Bitmap?>(null)}
    var failed by remember(id){mutableStateOf(false)}
    LaunchedEffect(id){try{bitmap=withContext(Dispatchers.IO){val bytes=load("/api/evaluaciones/imagenes/$id");android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.size)?:error("Imagen no disponible")}}catch(e:CancellationException){throw e}catch(e:Exception){failed=true}}
    val current=bitmap
    if(current!=null)Image(bitmap=current.asImageBitmap(),contentDescription="Imagen de apoyo de la evaluación",modifier=Modifier.fillMaxWidth().heightIn(max=200.dp),contentScale=androidx.compose.ui.layout.ContentScale.Fit)
    else StaffSub(if(failed)"Imagen adjunta; vista previa no disponible." else "Cargando imagen…")
}

private data class ContentQuestion(val id:Int,val text:String="",val explanation:String="",val points:String="10",val options:List<String> = listOf("",""),val correct:Int=-1,val picture:String?=null,val bytes:Int=0)

@Composable private fun ContentBuilder(contest:Boolean,data:Map<String,Any>,busy:Boolean,api:StaffApi,submit:(JSONObject)->Unit){
    val areas=data["areas"].objects().filter{it.str("codigo") in listOf("MAT","LECT")}
    val topics=(data["catalog"] as? JSONObject)?.optJSONArray("temas").objects()
    var addedTopics by remember{mutableStateOf(emptyList<JSONObject>())}
    var generalTopic by remember{mutableStateOf("")};var addingTopic by remember{mutableStateOf(false)};var topicName by remember{mutableStateOf("")};var topicBusy by remember{mutableStateOf(false)};var topicError by remember{mutableStateOf("")}
    val minimum=1
    var area by remember{mutableStateOf("")};var title by remember{mutableStateOf("")};var description by remember{mutableStateOf("")};var level by remember{mutableStateOf(if(contest)"AVANZADO" else "BASICO")}
    var manual by remember{mutableStateOf(false)};var seconds by remember{mutableStateOf("")};var reading by remember{mutableStateOf("")};var duration by remember{mutableStateOf("5")};var questions by remember{mutableStateOf((1..minimum).map{ContentQuestion(it)})};var next by remember{mutableIntStateOf(minimum+1)};var expanded by remember{mutableIntStateOf(1)}
    var preview by remember{mutableStateOf(false)};var readingPicture by remember{mutableStateOf<String?>(null)};var readingBytes by remember{mutableIntStateOf(0)};var imageTarget by remember{mutableIntStateOf(0)};var loadingImage by remember{mutableStateOf(false)};var imageError by remember{mutableStateOf("")}
    val context=LocalContext.current;val scope=rememberCoroutineScope();val locked=busy||loadingImage||topicBusy
    fun edit(id:Int,change:(ContentQuestion)->ContentQuestion){questions=questions.map{if(it.id==id)change(it) else it}}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->
        if(uri!=null){val target=imageTarget;loadingImage=true;imageError="";scope.launch{
            try{val (encoded,size)=withContext(Dispatchers.IO){
                val mime=context.contentResolver.getType(uri).orEmpty();require(mime in listOf("image/png","image/jpeg")){"Usa PNG o JPEG."}
                val bytes=context.contentResolver.openInputStream(uri)?.use{stream->val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192);while(true){val count=stream.read(buffer);if(count<0)break;out.write(buffer,0,count);require(out.size()<=2*1024*1024){"Imagen superior a 2 MB."}};out.toByteArray()}?:error("No se pudo leer la imagen.")
                "data:$mime;base64,${android.util.Base64.encodeToString(bytes,android.util.Base64.NO_WRAP)}" to bytes.size
            };if(target==0){readingPicture=encoded;readingBytes=size}else edit(target){it.copy(picture=encoded,bytes=size)}}catch(e:CancellationException){throw e}catch(e:Exception){imageError=e.message?:"No se pudo leer la imagen."}finally{loadingImage=false}
        }}
    }
    val isReading=areas.any{it.str("idArea")==area&&it.str("codigo")=="LECT"}
    val minSeconds=if(isReading)30 else 60
    val total=questions.mapIndexed{i,q->if(manual)q.points.toIntOrNull()?:0 else reparto20(questions.size,i)}.sum()
    val availableTopics=(topics+addedTopics).distinctBy{it.str("idTema")}.filter{it.str("idArea")==area}
    StaffCard{
        StaffTitle(if(contest)"Datos del concurso" else "Datos de la práctica")
        StaffChoice("Materia",area,areas.choices("idArea"){it.str("nombre")},!locked){v->if(v!=area){area=v;seconds="";reading="";generalTopic="";addingTopic=false;topicName="";topicError="";readingPicture=null;readingBytes=0}}
        StaffChoice("Tema general",generalTopic,availableTopics.choices("idTema"){it.str("nombre")},!locked&&area.isNotBlank()){generalTopic=it}
        StaffSub("Se aplica a todas las preguntas. Elige un tema que represente toda la actividad.")
        if(area.isNotBlank())TextButton(onClick={addingTopic=!addingTopic;topicName="";topicError=""},enabled=!locked){Text(if(addingTopic)"Cancelar nuevo tema" else "+ Nuevo tema")}
        if(addingTopic){
            StaffField("Nombre del tema",topicName,{topicName=it.take(120)},!locked)
            if(topicError.isNotBlank())Text(topicError,color=MaterialTheme.colorScheme.error)
            StaffButton("Registrar tema",!locked&&topicName.isNotBlank()){
                val newName=topicName.trim();val newArea=area
                val existing=availableTopics.firstOrNull{it.str("nombre").equals(newName,true)}
                if(existing!=null){generalTopic=existing.str("idTema");addingTopic=false}
                else {topicBusy=true;topicError="";scope.launch{try{
                    val result=withContext(Dispatchers.IO){api("/api/admin/contenido-temas","POST",obj("idArea" to newArea.toInt(),"nombre" to newName))} as JSONObject
                    val id=result.optLong("idTema");require(id>0){"No se recibió el identificador del tema."}
                    addedTopics=addedTopics+obj("idTema" to id,"idArea" to newArea.toInt(),"nombre" to newName)
                    generalTopic=id.toString();addingTopic=false
                }catch(e:CancellationException){throw e}catch(e:Exception){topicError=e.message?:"No se pudo registrar el tema."}finally{topicBusy=false}}}
            }
        }
        StaffChoice("Dificultad",level,listOf("BASICO" to "Básico","INTERMEDIO" to "Intermedio","AVANZADO" to "Avanzado"),!locked){level=it}
        StaffField("Título",title,{title=it.take(180)},!locked);StaffField("Descripción",description,{description=it.take(1500)},!locked,multiline=true)
        if(contest){StaffField("Duración total (minutos)",duration,{duration=it.filter(Char::isDigit).take(3)},!locked,numeric=true);StaffField("Segundos por pregunta (mín. $minSeconds)",seconds.ifBlank{minSeconds.toString()},{seconds=it.filter(Char::isDigit).take(3)},!locked,numeric=true);if(isReading)StaffField("Texto de lectura",reading,{reading=it.take(12000)},!locked,multiline=true)}
        else if(isReading){StaffField("Texto de lectura",reading,{reading=it.take(12000)},!locked,multiline=true);OutlinedButton(onClick={imageTarget=0;picker.launch("image/*")},enabled=!locked){Text(if(readingPicture==null)"Adjuntar imagen de lectura" else "Cambiar imagen de lectura")};if(readingPicture!=null){ContentImage(readingPicture!!);TextButton(onClick={readingPicture=null;readingBytes=0},enabled=!locked){Text("Quitar imagen")}}}
    }
    StaffTitle("Preguntas (${questions.size})")
    PuntajeStaff(manual,total,!locked){v->questions=questions.mapIndexed{i,q->q.copy(points=(if(manual)q.points.toIntOrNull()?:0 else reparto20(questions.size,i)).toString())};manual=v}
    if(loadingImage)LinearProgressIndicator(Modifier.fillMaxWidth());if(imageError.isNotBlank())Text(imageError,color=MaterialTheme.colorScheme.error)
    questions.forEachIndexed{index,q->key(q.id){StaffCard{
        Row(verticalAlignment=Alignment.CenterVertically){TextButton(onClick={expanded=if(expanded==q.id)-1 else q.id},enabled=!locked,modifier=Modifier.weight(1f)){Text("Pregunta ${index+1} · ${q.text.take(28).ifBlank{"Sin completar"}}")};TextButton(onClick={questions=questions.filter{it.id!=q.id}},enabled=!locked&&questions.size>minimum){Text("Quitar")}}
        if(expanded==q.id){
            StaffField("Enunciado",q.text,{v->edit(q.id){it.copy(text=v.take(2000))}},!locked,multiline=true)
            run {OutlinedButton(onClick={imageTarget=q.id;picker.launch("image/*")},enabled=!locked){Text(if(q.picture==null)"Adjuntar imagen (opcional)" else "Cambiar imagen")};if(q.picture!=null){ContentImage(q.picture);TextButton(onClick={edit(q.id){it.copy(picture=null,bytes=0)}},enabled=!locked){Text("Quitar imagen")}}}
            StaffField("Puntos",if(manual)q.points else reparto20(questions.size,index).toString(),{v->edit(q.id){it.copy(points=v.filter(Char::isDigit).take(2))}},!locked&&manual,numeric=true)
            StaffSub("Marca la respuesta correcta.")
            q.options.forEachIndexed{i,v->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(q.correct==i,{edit(q.id){it.copy(correct=i)}},enabled=!locked);OutlinedTextField(v,{x->edit(q.id){it.copy(options=it.options.mapIndexed{j,a->if(j==i)x.take(600) else a})}},Modifier.weight(1f),label={Text("Opción ${i+1}")},enabled=!locked);if(q.options.size>2)TextButton(onClick={edit(q.id){it.copy(options=it.options.filterIndexed{j,_->j!=i},correct=when{it.correct==i->-1;it.correct>i->it.correct-1;else->it.correct})}},enabled=!locked){Text("×")}}}
            OutlinedButton(onClick={edit(q.id){it.copy(options=it.options+"")}},enabled=!locked&&q.options.size<8,modifier=Modifier.fillMaxWidth()){Text("+ Agregar opción")}
            StaffField("Explicación",q.explanation,{v->edit(q.id){it.copy(explanation=v.take(2000))}},!locked,multiline=true)
        }
    }}}
    OutlinedButton(onClick={questions=questions+ContentQuestion(next);expanded=next;next++},enabled=!locked&&questions.size<20,modifier=Modifier.fillMaxWidth()){Text("+ Agregar pregunta")}
    val imageTotal=questions.sumOf{it.bytes}+(if(!contest&&isReading)readingBytes else 0)
    val problems=mutableListOf<String>()
    if(!areas.any{it.str("idArea")==area})problems.add("Selecciona la materia.")
    if(!availableTopics.any{it.str("idTema")==generalTopic})problems.add("Selecciona el tema general.")
    if(title.isBlank())problems.add("Escribe el título.")
    if(description.isBlank())problems.add("Escribe la descripción.")
    if(contest&&duration.toIntOrNull() !in 1..120)problems.add("Duración: entre 1 y 120 minutos.")
    if(isReading&&reading.isBlank())problems.add("Agrega el texto de lectura.")
    if(imageTotal>3*1024*1024)problems.add("Las imágenes no pueden superar 3 MB en total.")
    questions.forEachIndexed{i,q->
        val missing=mutableListOf<String>()
        if(q.text.isBlank())missing.add("enunciado")
        if(q.explanation.isBlank())missing.add("explicación")
        if(manual&&q.points.toIntOrNull() !in 1..20)missing.add("puntos (1–20)")
        if(q.correct !in q.options.indices)missing.add("respuesta correcta")
        if(q.options.any{it.isBlank()})missing.add("alternativas completas")
        if(q.options.map{it.trim().lowercase()}.distinct().size!=q.options.size)missing.add("alternativas distintas")
        if(missing.isNotEmpty())problems.add("Pregunta ${i+1}: ${missing.joinToString(", ")}.")
    }
    if(total!=20)problems.add("El total debe ser 20 puntos.")
    if(contest&&seconds.ifBlank{minSeconds.toString()}.toIntOrNull() !in minSeconds..600)problems.add("Tiempo por pregunta inválido.")
    val valid=problems.isEmpty()
    if(!valid)StaffCard{StaffTitle("Antes de publicar");problems.forEach{StaffSub(it)}}
    OutlinedButton(onClick={preview=true},enabled=!locked,modifier=Modifier.fillMaxWidth()){Text("Vista previa")}
    StaffButton(if(contest)"Publicar concurso" else "Publicar práctica",valid&&!locked){
        val payload=obj("idArea" to area.toInt(),"titulo" to title.trim(),"descripcion" to description.trim(),"dificultad" to level,"preguntas" to JSONArray(questions.mapIndexed{i,q->obj("enunciado" to q.text.trim(),"explicacion" to q.explanation.trim(),"idTema" to generalTopic.toLong(),"puntos" to if(manual)q.points.toInt() else reparto20(questions.size,i),"opciones" to JSONArray(q.options.map{it.trim()}),"correcta" to q.correct).apply{put("imagen",q.picture?:JSONObject.NULL)}}))
        if(contest){payload.put("duracionMinutos",duration.toInt());payload.put("tiempoPreguntaSegundos",seconds.ifBlank{minSeconds.toString()}.toInt());payload.put("lectura",if(isReading)reading else "")} else {payload.put("lectura",if(isReading)reading else "");payload.put("imagenLectura",if(isReading)readingPicture?:JSONObject.NULL else JSONObject.NULL)}
        submit(payload)
    }
    if(preview)AlertDialog(onDismissRequest={preview=false},title={Text(title.ifBlank{"Vista previa"})},text={Column(Modifier.heightIn(max=460.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){Text(description);StaffSub("Tema general: ${availableTopics.firstOrNull{it.str("idTema")==generalTopic}?.str("nombre")?:"Sin seleccionar"}");if(isReading){Text(reading);if(!contest)readingPicture?.let{ContentImage(it)}};questions.forEachIndexed{i,q->Text("${i+1}. ${q.text}",fontWeight=FontWeight.Bold);q.picture?.let{ContentImage(it)};q.options.forEachIndexed{j,o->Text("${'A'+j}. $o")}}}},confirmButton={TextButton(onClick={preview=false}){Text("Cerrar")}})
}

@Composable private fun ContentImage(encoded:String){
    val bitmap=remember(encoded){runCatching{val bytes=android.util.Base64.decode(encoded.substringAfter(','),android.util.Base64.DEFAULT);val options=android.graphics.BitmapFactory.Options().apply{inJustDecodeBounds=true};android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.size,options);var sample=1;while(maxOf(options.outWidth,options.outHeight)/sample>1200)sample*=2;options.inJustDecodeBounds=false;options.inSampleSize=sample;android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)}.getOrNull()}
    if(bitmap!=null)Image(bitmap.asImageBitmap(),"Imagen de apoyo",Modifier.fillMaxWidth().heightIn(max=180.dp),contentScale=androidx.compose.ui.layout.ContentScale.Fit) else StaffSub("Imagen adjunta; vista previa no disponible.")
}
