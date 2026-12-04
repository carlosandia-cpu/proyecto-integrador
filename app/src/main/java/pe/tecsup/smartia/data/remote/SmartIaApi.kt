package pe.tecsup.smartia.data.remote

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import org.json.JSONObject
import org.json.JSONTokener
import retrofit2.Call
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.HTTP
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.Part
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Url
import java.net.CookieManager
import java.net.CookiePolicy
import java.net.URI
import java.util.concurrent.TimeUnit

/** Retrofit usa las rutas existentes de Django; no crea una autenticación paralela. */
internal interface SmartIaService {
    @DELETE fun delete(@Url url: String): Call<ResponseBody>
    @HTTP(method = "DELETE", hasBody = true) fun deleteWithBody(@Url url: String, @Body body: RequestBody): Call<ResponseBody>
    @Multipart @POST fun upload(@Url url: String, @Part file: MultipartBody.Part): Call<ResponseBody>
    @GET fun get(@Url url: String): Call<ResponseBody>
    @POST fun post(@Url url: String, @Body body: RequestBody): Call<ResponseBody>
    @PUT fun put(@Url url: String, @Body body: RequestBody): Call<ResponseBody>
}

/** Cliente por sesión. Conserva cookies en memoria y la protección CSRF de Django. */
internal class SmartIaApi(server: String) {
    private val origin = server.trimEnd('/')
    private val cookies = CookieManager(null, CookiePolicy.ACCEPT_ORIGINAL_SERVER)
    private val json = "application/json; charset=UTF-8".toMediaType()
    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(185, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .addInterceptor { chain ->
            val original = chain.request()
            val uri = original.url.toUri()
            val headers = original.newBuilder().header("Accept", "*/*")
            cookies.get(uri, emptyMap()).forEach { (key, values) ->
                headers.header(key, values.joinToString("; "))
            }
            if (original.method !in listOf("GET", "HEAD", "OPTIONS")) {
                val csrf = cookies.cookieStore.get(uri)
                    .firstOrNull { it.name == "csrftoken" && !it.hasExpired() }?.value
                if (csrf != null) headers.header("X-CSRFToken", csrf)
                headers.header("Origin", origin)
                headers.header("Referer", "$origin/")
            }
            val response = chain.proceed(headers.build())
            cookies.put(uri, response.headers.toMultimap())
            response
        }.build()
    private val service = Retrofit.Builder().baseUrl("$origin/").client(http)
        .build().create(SmartIaService::class.java)

    fun clear() { cookies.cookieStore.removeAll() }

    fun signIn(email: String, password: String): JSONObject {
        clear()
        request("/sesion", "GET", null)
        return request("/sesion/ingresar", "POST", JSONObject().put("correo", email).put("clave", password)) as JSONObject
    }
    fun register(data: JSONObject): Any {
        clear()
        request("/sesion", "GET", null)
        return request("/sesion/registro", "POST", data)
    }
    // Las pantallas heredadas mantienen la misma interfaz síncrona; sus llamadas se ejecutan en Dispatchers.IO.
    fun request(path: String, method: String, data: JSONObject?): Any {
        val bytes = exchange(path, method, data)
        return if (bytes.isEmpty()) JSONObject.NULL else JSONTokener(bytes.toString(Charsets.UTF_8)).nextValue()
    }
    fun image(path: String): ByteArray = exchange(path, "GET", null)

    fun uploadEvaluationImage(bytes: ByteArray, mime: String): Long {
        require(bytes.isNotEmpty() && bytes.size <= 2_000_000)
        require(mime in listOf("image/png", "image/jpeg", "image/webp"))
        val ext = when (mime) { "image/png" -> "png"; "image/webp" -> "webp"; else -> "jpg" }
        val part = MultipartBody.Part.createFormData("archivo", "pregunta.$ext", bytes.toRequestBody(mime.toMediaType()))
        val response = service.upload("$origin/api/evaluaciones/docente/imagenes", part).execute()
        if (!response.isSuccessful) { response.errorBody()?.close(); error("No se pudo subir la imagen (HTTP ${response.code()}).") }
        val raw = response.body()?.use { it.string() } ?: error("Respuesta de imagen vacía.")
        return JSONObject(raw).getLong("idImagen")
    }

    private fun exchange(path: String, method: String, data: JSONObject?): ByteArray {
        require(path.startsWith("/") && !path.startsWith("//") && !path.contains('\\'))
        val url = origin + path
        val target = URI(url)
        val expected = URI(origin)
        require(target.host == expected.host && target.port == expected.port && target.scheme == expected.scheme)
        val body = if (data == null) ByteArray(0).toRequestBody(null) else data.toString().toRequestBody(json)
        val response: Response<ResponseBody> = when (method.uppercase()) {
            "GET" -> service.get(url).execute()
            "POST" -> service.post(url, body).execute()
            "PUT" -> service.put(url, body).execute()
            "DELETE" -> if (data == null) service.delete(url).execute() else service.deleteWithBody(url, body).execute()
            else -> error("Método HTTP no admitido: $method")
        }
        if (!response.isSuccessful) {
            val raw = response.errorBody()?.use { it.string() }.orEmpty()
            val message = runCatching {
                val j = JSONObject(raw)
                j.optString("mensaje", j.optString("message", j.optString("detail")))
            }.getOrDefault("")
            error(message.ifBlank {
                when (response.code()) {
                    401 -> "Sesión no válida. Inicia sesión nuevamente."
                    403 -> "Acceso no permitido o sesión caducada."
                    else -> "HTTP ${response.code()}. Comprueba Django y Spring Boot."
                }
            })
        }
        return response.body()?.use { it.bytes() } ?: ByteArray(0)
    }
}
