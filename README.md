# Fairy Expand

**Tres tiras de 200 LED. Un recorrido de 600 luces.** Una app Android independiente para montar un árbol con controladores Hello Fairy de dos generaciones, pintar cada LED y diseñar efectos que atraviesan las uniones.

[**Descargar el APK firmado**](https://github.com/SuperHector00/FairyExpand/releases/latest/download/FairyExpand-0.23.0-public.apk) · [Versiones](https://github.com/SuperHector00/FairyExpand/releases) · [Reportar un problema](https://github.com/SuperHector00/FairyExpand/issues)

![Ejemplos de las paletas y recorridos de Fairy Expand](docs/modos.svg)

## Un árbol, varios teléfonos

Para copiar un montaje, usa **Luces → Exportar**, pasa el JSON por privado y elige **Luces → Importar** en el otro teléfono. Contiene direcciones Bluetooth, mapa y ajustes. Evita publicarlo. Cierra la app en el teléfono anterior para liberar las conexiones. [Guía de transferencia y calibración](docs/guia.md)

<p align="center">
  <img src="docs/inicio.png" alt="Aurora en espiral y Arcoíris de seda" width="31%">
  <img src="docs/mas.png" alt="Pestaña Más" width="31%">
  <img src="docs/ruleta.png" alt="Ruleta para seis jugadores" width="31%">
</p>

**Espacio** ofrece nueve efectos que usan el ángulo y la altura de los LED. **Ruleta** señala un sector aleatorio con sonido opcional. **Mapa** estima posiciones con la cámara del teléfono y admite ajustes por LED. La cámara es opcional. Se guardan coordenadas locales, sin conservar fotos. El lector se probó con patrones sintéticos. Falta verificar la precisión en montajes reales.

<p align="center">
  <img src="docs/mapa.png" alt="Ajuste de posición manual y escaneo" width="36%">
  <img src="docs/audio.png" alt="Villancicos en el teléfono" width="36%">
</p>

**Audio** incluye diez melodías de [partituras históricas](app/src/main/assets/SONIDOS.md) con dos timbres y reproducción aleatoria en segundo plano. La notificación permite detenerlas. El modo Música de las luces funciona por separado.

## Qué probar primero

<p align="center">
  <img src="docs/banderas.png" alt="Reproducción directa" width="36%">
  <img src="docs/sin-movil.png" alt="Confirmación de guardado" width="36%">
</p>

**Efectos → Banderas** ofrece 13 paletas. Elige un país y deja las franjas fijas o guarda el movimiento en los tres controladores. Se representan los colores, sin escudos ni emblemas.

**Efectos → Clásicos** reúne las 80 escenas del controlador. La bombilla identifica las escenas que se reproducen sin móvil. Elige una tarjeta y espera la respuesta antes de cerrar la app. El botón **Recuperar escena nativa** reenvía la última escena que las tres tiras confirmaron. Si la versión con colores ajustados se ve extraña, prueba **Solo escena** para omitir la segunda escritura de la paleta.

**Efectos** reproduce al tocar una tarjeta o variante. El botón ▶ reproduce sin abrir los ajustes. Para conservar una animación compatible al alejarte, pulsa el icono de descarga, confirma y espera a que terminen los ocho pasos. Se sustituye el dibujo de las tres tiras.

**Más** es la quinta pestaña. Abre Ruleta, Audio, Espacio o Mapa. En Audio puedes elegir una, dos, tres o cinco vueltas por pista. La sesión multimedia ofrece portada, pausa, reinicio y siguiente. La superficie concreta de los controles depende del teléfono.

**Aurora en espiral** separa el avance de la luz y el giro del color. Prueba Seda · bajar y volver para ver el llenado, o bien Ondas sin apagar para mantener el fondo iluminado. En Editar puedes elegir Degradado. El dado ofrece mezclas opcionales.

**Segundo plano.** Puedes minimizar durante un efecto en vivo con el móvil cerca. El servicio Bluetooth se detiene al terminar el efecto, cerrar la tarea o perder definitivamente la conexión. No se mantiene un bloqueo permanente de CPU. Android puede reducir la actividad en suspensión. Para guardar una secuencia, permanece en la pantalla de envío hasta terminar.

**Luces → Horario diario** permite consultar y programar encendido y apagado en las tres tiras. Las horas iniciales son 17:00 y 00:00. El botón Leer consulta cuántas coinciden con esas horas. Programar sincroniza el reloj y solicita repetición diaria. No se activa al instalar. El controlador debe permanecer alimentado y admitir temporizadores compatibles. Programar usa las posiciones 2 y 3 del primer banco y sustituye sus horas inactivas. Si detecta horarios activos ajenos en ese banco, se detiene. El segundo banco no se consulta. Comprueba el resultado tras el envío y vuelve a leer después de un corte de corriente. La ejecución a la hora prevista queda pendiente de validación física.

El teléfono calcula ocho imágenes de todo el recorrido, omite los puentes configurados y envía a cada controlador solo su tramo orientado. Cada tira repite su parte por separado. El movimiento avanza a saltos, los pulsos se aproximan variando la cantidad de LED encendidos y puede haber desfase. Para tener todos los pasos y un reloj común, mantén la reproducción en directo. [Pruebas y límites](docs/autonomia.md).

**Conexión.** Las escenas con paleta empiezan con el brillo seleccionado. Si se interrumpe una conexión al enviar una escena, se intenta una vez más. Si falta una respuesta de posición, revisa el orden en Luces.

**Luces → Ajustes avanzados → Verificar 80 escenas** desconecta Bluetooth entre escenas. La app lee el estado antes de soltar las conexiones. No necesita usar la cámara. La prueba puede producir destellos, limita el brillo al 37 % y termina al salir de la aplicación.

**Efectos** incluye diez ondas con fondo iluminado. La espiral inicial baja desde la punta y vuelve. Estas animaciones de 600 LED necesitan la app abierta porque las calcula el teléfono.

**Audio** ofrece diez villancicos en dos timbres, con un tempo más alegre en Serie clásica. También puedes repetir el audio de un archivo local desde el selector de Android.


<p align="center">
  <img src="docs/lluvia.png" alt="Lluvia con cinco gotas ascendentes" width="36%">
  <img src="docs/seda.png" alt="Arcoíris de seda con fondo continuo" width="36%">
</p>

| Tarjeta | Variantes | Para empezar |
| --- | ---: | --- |
| Ondas continuas | 10 | **Espejo boreal** mueve dos frentes sobre el fondo encendido. |
| Seda viva | 17 | **Corazón en movimiento** anima el tercio central sobre un fondo fijo. **Trenza de colores** mueve franjas vecinas en sentidos opuestos. |
| Lluvia | 10 | **Gotas al cielo** sube desde la base. **Llovizna azul** desciende. Puedes cambiar la cantidad de gotas y los tonos. |
| Espirales | 21 | **Bruma de luna** suaviza el giro en los extremos y reduce la densidad de LED encendidos en los bordes de la estela. |
| Espiral clásica | 5 | **Turbo** avanza hasta cinco LED por paso. |

La lluvia sigue el cable en el sentido del montaje configurado. El resultado depende de cómo esté enrollado en el árbol. Las variantes de seda mantienen el fondo iluminado después de la carga inicial, excepto en los tramos omitidos.

## Espirales

<p align="center">
  <img src="docs/espirales.png" alt="Selección de espirales listas para reproducir" width="31%">
  <img src="docs/editar.png" alt="Origen, recorrido y ritmo en el editor" width="31%">
  <img src="docs/mezcla.png" alt="Ajuste del espacio de cada tono en el degradado" width="31%">
</p>

En Espirales, pulsa ▶ para empezar o abre la tarjeta y elige entre 21 variantes. En **Editar** puedes combinar dos orígenes, seis recorridos y cuatro ritmos. Prueba *Seda viva → Arcoíris de seda* para mantener todo el árbol iluminado, *Cometa polar* para una estela corta o *Fuego acelerado* para llenar el árbol cada vez más deprisa. Guarda una copia con tu nombre favorito.

- **Crear espiral con estos colores** toma hasta ocho tonos de una escena con paleta disponible. La espiral genera su propia animación. En el editor, selecciona un tono y ajusta la proporción que ocupa.
- **Música** cambia al motor de sonido de cada controlador. **Volver a…** reinicia el efecto anterior durante la misma sesión. No se solicita acceso al micrófono del teléfono.
- **Luces → Tramos verticales** omite los LED que suben por el tronco al inicio de las tiras 2 y 3. Ajusta por separado los dos tramos y comprueba las uniones con la guía. Estos recortes se aplican al dibujo y a los efectos por LED.
- Mantén el teléfono dentro del alcance Bluetooth para los efectos en vivo. La velocidad real depende del enlace Bluetooth y de cuántos LED cambien en cada paso.

## Por qué nació

En nuestro montaje, la app original detectaba las tres tiras en **Sincronizar**, pero solo dos aparecían en **Expandir**. Repetir un arcoíris en cada tramo cortaba el recorrido. Fairy Expand calcula los efectos por píxel en una sola secuencia, distribuye las posiciones entre tres controladores y permite invertir cada tramo por separado. No hace falta modificar el firmware.

<p align="center">
  <img src="docs/pino.png" alt="Editor del pino 3D con pintura por LED" width="36%">
  &nbsp;&nbsp;
  <img src="docs/color.png" alt="Selector radial ampliado y ajustes de blanco" width="36%">
</p>

*Capturas reales de las versiones de desarrollo en Android. El gráfico superior ilustra los efectos.*

## Qué puedes hacer

| Familia | Prueba |
| --- | --- |
| Arcoíris | Giro de seda, Espejo, Ida y vuelta, Tres vueltas |
| Movimiento | Un punto, cinco en fila, cinco repartidos, cometas y rebote |
| Destellos | Noche azul, Azul entre estrellas, Nieve lenta y Diamantes |
| Blancos | Porcelana, Nieve y Luz de luna con intensidad variable |
| Paisajes | Océano lunar, Cerezo, Bosque de menta y Solsticio |
| Dibujo | Gira el pino, ajusta la espiral, pinta a mano o usa la matriz |
| Música | Cuatro modos del controlador con tres sensibilidades |

Además de los efectos propios, la app contempla 80 identificadores de escenas del controlador. Algunas variantes se reinterpretan en el teléfono para evitar discrepancias entre modelos. Puedes cambiar la velocidad, los colores o la densidad según el efecto y guardar copias.

## Instalar y montar

Esta edición está pensada para **Android 12 o superior** y un conjunto de **dos M2 y una 1RSL8 de 200 LED cada una**. No se ha validado con otros conjuntos.

1. Instala el APK de Releases y concede acceso a dispositivos cercanos. Cierra otras apps que mantengan conexiones con las tiras.
2. Abre **Luces → Configurar direcciones Bluetooth**. Introduce las tres direcciones BLE de tus propios controladores, separadas por dos puntos. Puedes consultarlas con un explorador BLE de Android, encendiendo una tira a la vez. Asigna las M2 a Cometa y Estrella y la diferente a Rodolfo. Las direcciones se guardan localmente.
3. Pulsa **Guardar y buscar**. Usa **Identificar por color** para localizar cada tramo. Ponlos en orden con las flechas y cambia los nombres si quieres.
4. Selecciona el extremo por el que debe entrar el efecto. Si dos USB quedan juntos, elige **Punta → USB** y después **USB → Punta**. Alimenta cada tira por separado.
5. Usa **Probar uniones** y sigue el punto blanco. Para un efecto continuo, empieza con **Arcoíris → Giro de seda**.

Los efectos calculados en el teléfono requieren mantener la app abierta. Los efectos internos del controlador pueden ignorar la inversión y reaccionar de forma distinta al sonido. Dibujar puede sustituir el último dibujo DIY del controlador. Algunas escenas parpadean.

## Resultados y límites

[Prueba con desconexión entre escenas](docs/autonomia.md)

- En el montaje de desarrollo observamos con cámara el paso de la luz entre los tres tramos. Con las tiras enrolladas no fue posible verificar visualmente cada LED de las uniones.
- **Similitud de color estimada por el creador del montaje: alrededor del 98 %** en los tonos que mejor coincidían. Es una apreciación visual subjetiva. No se midió con colorímetro y no se garantiza para todas las escenas, brillos o tiras.
- En una prueba anterior con la conexión abierta, los tres controladores devolvieron los 80 identificadores esperados. Eso confirma la lectura del modo. No garantiza que los 240 resultados visuales sean idénticos.
- Se probaron por software los seis órdenes y las ocho combinaciones de dirección posibles, además de 1.104 vistas del pino. La configuración manual de direcciones es nueva en esta edición pública y aún requiere validación física independiente.

## Compilar

Usa JDK 17, Gradle 8.11.1 y Android SDK 36 con Build Tools 36.0.0. Configura ANDROID_HOME o abre el proyecto con Android Studio.

```sh
gradle :app:assembleDebug :app:lintDebug
```

La compilación de publicación usa R8 y reducción de recursos. El APK de desarrollo queda en `app/build/outputs/apk/debug/`. Los programas de comprobación están en [tests](tests). El APK público usa el identificador `io.github.superhector00.fairyexpand` y puede coexistir con la edición personal.

## Créditos

Proyecto de [SuperHector00](https://github.com/SuperHector00). Gracias a **Hysiry**, desarrollador de [Hello Fairy en Google Play](https://play.google.com/store/apps/details?id=com.hsr.hellofairy1), por la aplicación original que motivó este proyecto de interoperabilidad. Fairy Expand es independiente y no está afiliado ni respaldado por Hysiry. No incluye el APK original ni firmware.

Iconos de [Lucide](https://lucide.dev/) · [Aviso de licencia](app/src/main/assets/LUCIDE-LICENSE.txt). Interfaz con Jetpack Compose y Material 3.
