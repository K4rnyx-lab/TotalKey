# TotalKey

Teclado para Android con el aspecto de un teclado moderno de móvil y, cuando hacen falta, **las teclas de un ordenador**:
Esc, F1–F12, Tab, Ctrl, Alt, Insert, Supr, Inicio, Fin, Re Pág, Av Pág y las flechas.

**Creado por KnX & Claude (Anthropic)** · Copyright © 2026 KnX

- Las teclas de PC salen y se esconden con el botón **PC**. Ctrl y Alt se quedan enganchadas hasta la tecla siguiente.
- Las sugerencias están siempre a la vista; las herramientas se abren con el botón de los cuadraditos.
- Corrección, diccionarios, emoticonos, portapapeles, temas y tamaño de las teclas a elegir.
- No pide permiso de Internet: lo que escribes no sale de tu aparato.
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

## Licencia

GNU General Public License versión 3 ([LICENSE](LICENSE)). Las partes que vienen de AOSP están además bajo
[Apache 2.0](LICENSE-Apache-2.0). Los dibujos de HeliBoard conservan su licencia ([CC BY-SA 4.0](LICENSE-CC-BY-SA-4.0)).
