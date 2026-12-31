# Qué sigue funcionando al alejarse

**Efectos** calcula cada cambio en Android. Si se corta la conexión, puede quedar la última imagen. Para guardar un recorrido, abre una variante y confirma el guardado con el icono de descarga antes de alejarte. Se sustituye el dibujo DIY. El teléfono prepara ocho imágenes de 600 posiciones y envía ocho fragmentos de 200 a cada controlador. Las escenas nativas siguen disponibles.

**Efectos → Banderas** ofrece 13 combinaciones de colores. Son franjas sin escudos. Pulsa **Dejar franjas fijas** para enviar un dibujo o confirma el icono de descarga para usar el ciclo de ocho pasos.

## Cómo corregir un desfase repetible

1. En Luces, identifica cada controlador. Comprueba primero el orden y la dirección de los tramos.
2. En Ajustes avanzados, abre Desfase sin móvil. Suma un paso a la tira que llegue tarde o resta uno a la que se adelante.
3. Pulsa Reenviar con ajustes. Vuelve a cero si el desfase cambia entre arranques. Cada paso desplaza un octavo del ciclo de esa tira.

El ajuste modifica la imagen de inicio y conserva la velocidad. No hay un reloj externo que corrija la deriva mientras el móvil está ausente. La duración de la carga depende de la conexión. Espera a que los tres controladores respondan. Una lectura DIY reconoce el modo, pero no certifica que estén intactas las ocho imágenes.

## Pruebas del montaje de desarrollo

Se usaron tres tiras de 200 LED, dos M2 y una RSL8. Se observó una cara del árbol a cinco muestras por segundo. La estrella tiene luz independiente y afecta especialmente la medición superior. Las zonas de cámara se solapan con tramos distintos. No son lecturas de LED individuales.

- Con secuencias de tres y ocho dibujos de prueba se observó cambio de color tras forzar el cierre de Android y también al apagar y encender por Bluetooth. A velocidad de controlador 90 se observó una repetición de unos 2,4 segundos en el centro y la base.
- El desplazamiento aparente entre esas dos zonas cambió entre cargas. Un retardo experimental de 160 ms en comandos finales agravó la diferencia. Se descartó ese retardo en la versión distribuida.
- No se probó quitar la alimentación USB. Si se pierde el ciclo, usa Reenviar con ajustes. La app conserva la última secuencia con lectura DIY de los tres controladores.
- La edición pública requiere validar el montaje propio. Las medidas proceden de la edición personal. No se actualizó el firmware.

## Escenas internas

[Resultados de las 80 escenas](comparacion.csv). En una pasada anterior 77 devolvieron el identificador esperado de los tres controladores. La lectura fue incompleta en 10, 67 y 69. Las ventanas breves tras la desconexión no permiten decidir si una escena lenta está inmóvil. Los mínimos y medianas representan píxeles iluminados de la cámara a resolución reducida. El cambio de color compara proporciones RGB en pequeñas regiones iluminadas separadas unos 600 ms. No expresa porcentaje de coincidencia ni precisión de color.

## Verificación del horario

Al consultar el primer banco de temporizadores de los tres controladores, dos devolvieron cuatro entradas desactivadas y el tercero devolvió posiciones vacías. No se modificaron durante la prueba. Se probaron 2.880 combinaciones de codificación y lectura en software. Falta verificar el encendido y apagado físico con el teléfono fuera de alcance.

La prueba de espiral con la versión 0.20.0 registró ciclos de luminosidad de unos 2,4 segundos en el centro y la base después de forzar el cierre. La cobertura de la cámara no permitió certificar cada unión. La versión 0.22.0 mantiene el generador de secuencias y cambia la interfaz de envío.

## Segundo plano en 0.23.0

En un OPPO, al volver a Inicio con Aurora en espiral activa, los registros de la aplicación mostraron la ida, la vuelta y el comienzo del ciclo siguiente. El teléfono permaneció cerca. Esta prueba verifica el envío desde Android. Queda por comprobar visualmente la continuidad entre tiras y medir el consumo con la pantalla bloqueada.
