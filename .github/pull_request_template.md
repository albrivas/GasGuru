<!-- Título en inglés: `<Type> - Short description in English`. El cuerpo, en español, salvo «Closes #», que GitHub necesita para cerrar la issue. Los títulos de sección no se cambian; quita las secciones sin contenido salvo «Closes #», «¿Qué cambia?» y «¿Cómo se ha probado?». -->
Closes #<issue>

## ¿Qué pasaba?
<Dos o tres frases para quien no ha leído la issue: qué faltaba o qué fallaba.>

## ¿Qué cambia?
<Lo que nota quien usa la app o el equipo, en viñetas.>

## ¿Cómo se ha resuelto?
<El enfoque en pocas viñetas: decisiones y desviaciones del plan, con su porqué.>

## ¿Cómo se ha probado?
<!-- Una fila por CA de la issue. Resultado: ok, falla, sin probar, pasa o necesita una persona. La captura de un CA de dispositivo va en Evidencia como ![CA-n](ruta absoluta del .png): open-pr.py la sube a la rama qa-evidence y la cambia por `<img>` con 240 px de ancho. -->
| CA | Cómo | Resultado | Evidencia |
|---|---|---|---|
| CA-1 | En emulador Android / simulador iOS | ok | <capturas> <qué se ve> |
| CA-2 | Test | pasa | `NombreTest`: <qué demuestra> |

## A tener en cuenta
<Lo que tiene que comprobar o hacer una persona, riesgos y hallazgos menores de la revisión.>
