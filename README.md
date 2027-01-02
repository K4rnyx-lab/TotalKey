# TotalKey

**Teclado Para Móvil Y Tableta**

Teclado para Android con el aspecto de un teclado moderno de móvil y, cuando hacen falta, **las teclas de un ordenador**:
Esc, F1–F12, Tab, Ctrl, Alt, Insert, Supr, Inicio, Fin, Re Pág, Av Pág y las flechas.

**Creado por KnX & Claude (Anthropic)** · Copyright © 2026 KnX

- Las teclas de PC salen y se esconden con el botón **PC**. Ctrl y Alt se quedan enganchadas hasta la tecla siguiente.
- Las sugerencias están siempre a la vista; las herramientas se abren con el botón de los cuadraditos.
- Corrección, diccionarios, emoticonos, portapapeles, temas y tamaño de las teclas a elegir.
- **Respeta tu privacidad**: no pide permiso de Internet, así que lo que escribes no sale de tu aparato.
- Desde Android 5.0.

## De dónde sale

TotalKey es una versión modificada de [HeliBoard](https://github.com/HeliBorg/HeliBoard) 4.2 (commit `0c60dff`),
que a su vez viene de OpenBoard y del teclado de Android (AOSP). El mérito de esa base es de Helium314, de quienes
colaboran en HeliBoard y OpenBoard y del Android Open Source Project; sus avisos de autoría siguen en cada archivo.
Su presentación original está en [docs/README-HeliBoard.md](docs/README-HeliBoard.md).

Lo propio de TotalKey está en `app/src/main/java/es/k4rnyx/totalkey/` y en los recursos que empiezan por `tk_`.

## Compilar

```
./gradlew :app:assembleRelease
./gradlew :app:testDebugUnitTest --tests '*TotalKeyTest*'
```

## Las sugerencias en español

El diccionario y el modelo de frases (`assets/dicts/main_es.dict` y `assets/frases/es.frases`) se han hecho para TotalKey
contando palabras en textos libres. No se incluye ningún texto, solo cuentas. Gracias a quienes los comparten:

- [ParaCrawl](https://paracrawl.eu/) (CC0) y [Common Voice](https://commonvoice.mozilla.org/) (CC0)
- [Tatoeba](https://tatoeba.org/) (CC BY 2.0) y [MASSIVE](https://github.com/alexa/massive) (CC BY 4.0)
- [FrequencyWords](https://github.com/hermitdave/FrequencyWords), de los subtítulos de OpenSubtitles (CC BY-SA 4.0)
- [dictionary-es](https://github.com/wooorm/dictionaries), de RLA-ES (GPL, LGPL o MPL)

Los programas que los hacen están en `herramientas/frases`, y `Medidor` mide los aciertos con el teclado de verdad.
Todo funciona dentro del aparato: TotalKey no tiene permiso de Internet.

## Licencia

GNU General Public License versión 3 ([LICENSE](LICENSE)). Las partes que vienen de AOSP están además bajo
[Apache 2.0](LICENSE-Apache-2.0). Los dibujos de HeliBoard conservan su licencia ([CC BY-SA 4.0](LICENSE-CC-BY-SA-4.0)).
