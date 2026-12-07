# Pulso de Karpo Java (framework)
Actualizado: 2026-12-07 · por: sesión del dominio · commit: 06af52c
## Hecho últimamente
- 2026-12-07 · Añadido el envoltorio de Maven (mvnw, Maven 3.9.16) para construir sin instalar nada · 06af52c
- 2026-12-07 · Instalada la forma de trabajo con roles, auditores y asesor, adaptada a Java · PR 1
- 2026-12-07 · Repositorio abierto: licencia, README y cuestionarios de la primera tarea · bbcfcde
## En curso
- Dominio (`domain`, `vocab`, `spec`, `traits`): el análisis está hecho y el plan se paró tras tres revisiones sin aprobar; aún no hay código ni pruebas portadas · carril/dominio
## Falta, por orden
1. `domain/approval` de karpo-fw-go v0.3.0 — fuera del alcance del dominio; se porta cuando el dominio esté fusionado
2. Aplicación, eventos y repositorios en memoria — depende del dominio
3. Persistencia SQL y su batería de conformidad — depende de la aplicación
4. Serialización JSON y de texto (Money, Date, ValidPeriod, identificadores tipados) — la trae la tarea que incorpore Jackson; cinco sub-casos de prueba de Go esperan aquí
5. Distribución (HTTP), observabilidad y el resto — depende de la persistencia
## Espera a Javier
- Decidir qué hacer con el plan del dominio parado: debe incorporar el analizador de IP de Go (`net/netip`) para correo y URL y corregir el plegado de mayúsculas en tres pares de caracteres
- Confirmar las coordenadas `io.github.jhermoso:karpo-fw-java` y el paquete raíz `io.github.jhermoso.karpo.fw`; se pueden cambiar hasta publicar un artefacto
- Aceptar que entre código traducido de `net/mail`, `net/url` y `net/netip` de Go (BSD-3-Clause, compatible con GPL-2.0), con cabecera, `THIRD-PARTY-NOTICES.md` y línea en el README
- Dar por buenas las desviaciones respecto a Go: sin valores cero (ausencia con `Optional`), los `record` validan al construirse, un `null` donde Go tolera nil lanza excepción, sin envolturas de errores, sin cancelación ni plazo en el contexto, y texto y Unicode que no coinciden en todos los bordes
- Revisar y fusionar la PR del dominio cuando exista
## Demo
- `.\mvnw.cmd -v` (con JAVA_HOME apuntando a un JDK 25) muestra el envoltorio de Maven; todavía no hay código del framework que ejecutar
