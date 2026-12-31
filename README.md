# Fairy Expand

**Tres tiras de 200 LED. Un recorrido de 600 luces.** Una app Android independiente para montar un árbol con controladores Hello Fairy de dos generaciones, pintar cada LED y diseñar efectos que atraviesan las uniones.

[**Descargar el APK firmado**](https://github.com/SuperHector00/FairyExpand/releases/latest/download/FairyExpand-0.17.0-public.apk) · [Versiones](https://github.com/SuperHector00/FairyExpand/releases) · [Reportar un problema](https://github.com/SuperHector00/FairyExpand/issues)

![Ejemplos de las paletas y recorridos de Fairy Expand](docs/modos.svg)

## Un árbol, varios teléfonos

Para copiar un montaje, usa **Luces → Exportar**, pasa el JSON por privado y elige **Luces → Importar** en el otro teléfono. Contiene direcciones Bluetooth, mapa y ajustes. Evita publicarlo. Cierra la app en el teléfono anterior para liberar las conexiones. [Guía de transferencia y calibración](docs/guia.md)

<p align="center">
  <img src="docs/inicio.png" alt="Espirales y auroras" width="31%">
  <img src="docs/espacio.png" alt="Efectos espaciales" width="31%">
  <img src="docs/ruleta.png" alt="Ruleta para seis jugadores" width="31%">
</p>

**Espacio** ofrece nueve efectos que usan el ángulo y la altura de los LED. **Ruleta** señala un sector aleatorio con sonido opcional. **Mapa** estima posiciones con la cámara del teléfono y admite ajustes por LED. La cámara es opcional. Se guardan coordenadas locales, sin conservar fotos. El lector se probó con patrones sintéticos. Falta verificar la precisión en montajes reales.

<p align="center">
  <img src="docs/mapa.png" alt="Ajuste de posición manual y escaneo" width="36%">
  <img src="docs/audio.png" alt="Villancicos en el teléfono" width="36%">
</p>

**Audio** incluye diez melodías de [partituras históricas](app/src/main/assets/SONIDOS.md) con dos timbres y reproducción aleatoria en segundo plano. La notificación permite detenerlas. El modo Música de las luces funciona por separado.

## Qué probar primero

<img src="docs/sin-movil.png" alt="Escenas de los controladores" width="36%">

**Sin móvil** agrupa ocho escenas del controlador. Pulsa ▶ y espera la lectura antes de salir. La lectura identifica la escena, sin medir la luz emitida. No se requiere una conexión permanente para enviar estas escenas.

**Movimiento por tira** ofrece seis patrones DIY con movimiento local según el [protocolo de las guirnaldas](https://github.com/nzrutman/hello_fairy_ble/blob/main/PROTOCOL_STRING.md#single-row-diy-patterns). Se reemplaza el último dibujo. La compatibilidad depende del controlador. Cada ciclo recorre 200 LED y puede perder fase respecto a las otras tiras. Pendiente de verificación visual.

**En vivo** incluye diez ondas con fondo iluminado. La espiral inicial baja desde la punta y vuelve. Estas animaciones de 600 LED necesitan la app abierta porque las calcula el teléfono.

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
- Mantén la app en primer plano para las animaciones por LED. La velocidad real depende del enlace Bluetooth y de cuántos LED cambien en cada paso.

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

- En el montaje de desarrollo observamos con cámara el paso de la luz entre los tres tramos. Con las tiras enrolladas no fue posible verificar visualmente cada LED de las uniones.
- **Similitud de color estimada por el creador del montaje: alrededor del 98 %** en los tonos que mejor coincidían. Es una apreciación visual subjetiva. No se midió con colorímetro y no se garantiza para todas las escenas, brillos o tiras.
- Los tres controladores devolvieron los 80 identificadores esperados en el barrido de desarrollo. Eso confirma la lectura del modo. No garantiza que los 240 resultados visuales sean idénticos.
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
