# TotalKey: notas para seguir

Teclado de Android de KnX, hecho con Claude a partir de HeliBoard 4.2 (GPL-3.0). **Se habla en castellano.** Aparatos: Galaxy A55 y tableta
SM-P605 con Android 5.1.

## Estado (2/1/2027)

**Prueba 13** (0.13.0, versionCode 14), con `docs/listas/prueba-13.json`, en la rama `claude/nice-lamport-cr90z9`; `main` sigue en la 0.9.0. Lo cambiado: los teclados
de números (no se podían poner los dos puntos). Las pruebas 11, 12 y 13 salieron bien en los dos aparatos. Solo falta un día o dos de uso diario. Enseñar capturas y **compilar solo cuando lo diga**. Cuando todo esté bien: unir a `main` y
publicar la 1.0 en Releases con un flujo de GitHub como el de TotalTeca Android, con la misma llave, guiando paso a paso.
Los Word se leen con `python3 -I herramientas/listas/leer.py archivo.docx`.

## Apuntado

- Publicar la 1.0 con el **manual en PDF**: `docs/manual/manual.html`, con las capturas de las pruebas en `img/`; se hace con
  `NODE_PATH=$(npm root -g) node docs/manual/haz.js TotalKey-manual.pdf`. Visto bueno dado; comprobado contra la aplicación con la 0.13.0.

- Publicar: `.github/workflows/compilar.yml`, a mano desde Actions con «Publicar» y solo desde `main`; notas en `distribucion/notas-version.md`. Necesita el secreto
  `ANDROID_KEYSTORE` (el `debug.keystore` en base64). Lleva `docs/manual/TotalKey-manual.pdf`: rehacerlo si cambia el manual. Probado en GitHub sin publicar: bien. Falta poner el secreto con su ayuda y subir a la 1.0.

## Decidido

- Aspecto de Gboard, letra del sistema, fila de números, símbolos en las esquinas, panel de iconos con la cuadrícula (X abierto), botón PC.
- Hasta escribir, en la barra: Ajustes, Portapapeles, Traducir (si hay algo seleccionado) y Dictar; al escribir, sugerencias.
- Sin permiso de Internet, nunca. El traductor es la aplicación de Google; sin conexión se abre entera, y si no está, el navegador.
- «Borrar todo» sale al mantener la tecla de borrar, con «Deshacer». Lo copiado sale en una pastilla hasta que se escribe y vuelve si no se ha pegado.
- Al dejar pulsada una tecla, primero el símbolo de la esquina y luego lo más usado en el idioma puesto.
- Grosor de la letra: 0 de fábrica, de -5 a +5 (desde la 0.11.0 el 0 es lo que antes era +1, lo único que tenía cambiado).
- La copia de seguridad lleva también lo aprendido (`aprendido/` dentro del zip). Las siglas se ponen solas en mayúsculas.
- Espacio como en Gboard: al tocar una sugerencia se pone solo; si detrás viene un signo, «hola, »; igual si la palabra la ha corregido el espacio.
- Palabras habituales: con dos letras solo las de uso diario («hola»), las raras de cada uno desde la tercera; con el espacio se ponen, menos si lo escrito ya es una palabra corriente («en»).
- Palabras pegadas («alfinalnofuimos», «porfavor»): `Dedos.separa` las parte y el espacio las pone separadas. Lo que el modelo da por bueno, en `PEGADAS`.
- Símbolos de las esquinas: su tamaño va aparte del de la letra, en el menú Tamaño de los cuadraditos (50 a 130 %); la letra se aparta si la tocan.
- Tecla de aceptar (`Aceptar.kt`): lo que pide la aplicación no se toca; si no pide nada, lupa en buscadores y flecha en casillas de una línea. En mensajes ↵ baja de línea y
  «enviar» sale al dejarla pulsada, a la izquierda del todo para no enviar sin querer, salvo en las aplicaciones de `CON_BOTON`, que llevan su botón.
- Casillas de números, fechas y horas (`TecladoDeNumeros`, `layouts/number`): «:», «/», espacio y «ABC» siempre a la vista; «?123» vuelve. El cambio se hace al soltar la tecla, o se escribe lo que quede debajo.
- Subtítulo en todas partes (acerca de, bienvenida, manual, GitHub y anuncio): «Teclado Para Móvil Y Tableta» (`tk_lema`), y debajo «Respeta tu privacidad» (`tk_privacidad`), en vez de «sin permiso de Internet».
- No escribe deslizando. Icono 4b. Firma: «Creado por KnX & Claude (Anthropic)», © 2026 KnX, con crédito a HeliBoard, OpenBoard y AOSP.

## Normas

- No mandar versiones a medio probar. Enseñar capturas y opciones antes de decidir un diseño. Todo lo que borra pide confirmación o se deshace.
- Cada lista, en JSON y en Word, con pasos numerados uno por línea y la casilla de respuesta vacía:
  `NODE_PATH=$(npm root -g) node herramientas/listas/lista.js docs/listas/prueba-N.json salida.docx` y luego `zip -qd salida.docx '*/'`.
- Repositorio público: ni mensajes, ni capturas, ni datos suyos, ni llaves de firma.
- Gastar poco: pocos pasos, agrupados, y sin volcar textos largos.

## Compilar

- Hace falta el SDK de Android (platforms android-37.0, build-tools 36.0.0, NDK 28.2.13676358) en `/opt/android`, Java 21 y
  `sdk.dir=/opt/android` en `local.properties`. Se baja de `dl.google.com`.
- **Llave de firma**: pedir al usuario `llave-de-firma.zip`, sacar `debug.keystore` y ponerla en `~/.android/` **antes** de compilar. El certificado
  ha de empezar por `8346b099ae23`; con otra llave no se puede actualizar lo instalado y se pierden sus palabras. Nunca al repositorio.
- `./gradlew --no-daemon :app:assembleRelease` (3 o 4 minutos). Comprobar versión, que no pida INTERNET, el certificado y `zipalign -c -P 16 4`.

## Probar

- `CAPTURAS=/carpeta ./gradlew --no-daemon :app:testDebugUnitTest --tests '*TotalKeyTest*' --tests '*FrasesTest*' --tests '*SuggestTest*' --tests '*InputLogicTest*'`
  y `python3 herramientas/res.py`. `insertLetterIntoWordHangulFails` y `detectEmojisAtEndFails` ya fallaban en HeliBoard.
- `Medidor.noInsiste` escribe de punta a cabo con el motor nativo: necesita `MEDIR_LIB`, la biblioteca hecha con `herramientas/nativo/CMakeLists.txt`.
- Lo propio está en `app/src/main/java/es/k4rnyx/totalkey/`: `Dedos` (corrección), `Frases` (modelo), `Memoria` (lo aprendido), `Deshacer`, `Traductor`,
  `Letra`, `PanelHerramientas`, `Siglas`.
- Siglas: `herramientas/siglas/haz.py` junta `fuentes.txt`, `categorias.txt` y `propias.txt` en `assets/frases/siglas.txt`; con «?», solo se ofrecen; con «=», jerga que no se toca.
- Las variables `MEDIR_*` no cuentan como entrada para Gradle: con ellas, `--rerun`, o devuelve la medida anterior.
- `siglasYPalabrasAlargadas` también necesita `MEDIR_LIB`, y no puede ir en la misma tanda que `Medidor` salvo con `forkEvery = 1` en un script de `~/.gradle/init.d` (con `maxParallelForks = 3`, todo en 3 minutos). Si Maven Central da 429, usar
  `https://maven-central.storage-download.googleapis.com/maven2` desde `~/.gradle/init.d`.
- Diccionario: `herramientas/diccionario/`. Los textos de los que salió el modelo (varios GB) no se guardan; con `assets/frases/es.frases` y
  `haz_dic.py` se rehace el diccionario. Para añadir palabras sueltas, meterlas en `es.frases`, que va ordenado por bytes.
