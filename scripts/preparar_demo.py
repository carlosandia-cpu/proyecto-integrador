"""Instala las fuentes SQL del equipo en una base de exposición independiente."""
import os
from pathlib import Path
import re
import pymysql
from pymysql.constants import CLIENT

db_name="smartia_expo"
base=Path(__file__).resolve().parents[1]/"database"
con=pymysql.connect(host=os.getenv("DB_HOST","127.0.0.1"),port=int(os.getenv("DB_PORT","3306")),user=os.environ["DB_USER"],password=os.environ.get("DB_PASSWORD",""),charset="utf8mb4",autocommit=True,client_flag=CLIENT.MULTI_STATEMENTS)
with con,con.cursor() as cur:
    cur.execute("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=%s",(db_name,))
    if cur.fetchone()[0]:
        cur.execute("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=%s AND table_name='smartia_instalacion_demo'",(db_name,))
        if not cur.fetchone()[0]:raise SystemExit("Existe smartia_expo sin marca de instalación completa. Usa otra instancia de MariaDB o respalda y revisa esa base antes de continuar.")
        print("Se reutiliza smartia_expo. Tus cuentas, matrículas y resultados se conservan.")
    else:
        for nombre in ["000_estructura_limpia","000_catalogo_demo","001_organizacion_escolar","002_kairos_historial","003_evaluaciones_docentes","004_formularios_docentes","005_continuidad"]:
            sql=(base/(nombre+".sql")).read_text(encoding="utf-8-sig")
            sql=re.sub(r'(?im)^(USE |CREATE DATABASE IF NOT EXISTS )smartia_v2\b',r'\g<1>'+db_name,sql)
            cur.execute(sql)
            while cur.nextset():pass
            print(nombre,"OK")
        cur.execute("CREATE TABLE smartia_expo.smartia_instalacion_demo(version INT PRIMARY KEY)")
        cur.execute("INSERT INTO smartia_expo.smartia_instalacion_demo VALUES(5)")
        print("Base independiente smartia_expo lista.")
    # Migracion idempotente tanto para instalaciones existentes como nuevas.
    cur.execute("USE smartia_expo")
    cur.execute((base/"006_oportunidades_por_concurso.sql").read_text(encoding="utf-8-sig"))
    while cur.nextset(): pass
    print("006_oportunidades_por_concurso OK")

    cur.execute((base/"007_catalogo_practicas.sql").read_text(encoding="utf-8-sig"))
    while cur.nextset(): pass
    print("007_catalogo_practicas OK")

    cur.execute("SELECT IS_NULLABLE FROM information_schema.columns WHERE table_schema=%s AND table_name='estudiantes' AND column_name='grado'",(db_name,))
    columna=cur.fetchone()
    if columna is None: raise SystemExit("No se encontro estudiantes.grado; revisa la base de exposicion.")
    if columna[0] != "YES":
        cur.execute((base/"008_registro_estudiantes.sql").read_text(encoding="utf-8-sig"))
        while cur.nextset(): pass
    print("008_registro_estudiantes OK")

    cur.execute((base/"009_contenido_educativo.sql").read_text(encoding="utf-8-sig"))
    while cur.nextset(): pass
    print("009_contenido_educativo OK")

    cur.execute((base/"010_imagenes_practicas.sql").read_text(encoding="utf-8-sig"))
    while cur.nextset(): pass
    print("010_imagenes_practicas OK")

    cur.execute((base/"011_concursos_exposicion.sql").read_text(encoding="utf-8-sig"))
    while cur.nextset(): pass
    print("011_concursos_exposicion OK")

    cur.execute((base/"012_concursos_lectura_tiempo.sql").read_text(encoding="utf-8-sig"))
    while cur.nextset(): pass
    print("012_concursos_lectura_tiempo OK")
