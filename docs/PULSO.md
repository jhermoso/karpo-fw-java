# Pulso de Karpo Java (framework)
Actualizado: 2026-12-07 · por: sesión del dominio · commit: 14f3e37
## Hecho últimamente
- 2026-12-07 · Dominio portado a Java 25 (`domain`, `vocab`, `spec`, `traits`) con sus pruebas, cobertura de JaCoCo por encima del 80 % y mutación medida paquete a paquete; `docs/correspondencias.md` recoge cada divergencia con Go · carril/dominio
- 2026-12-07 · Añadido el envoltorio de Maven (mvnw, Maven 3.9.16) para construir sin instalar nada · 06af52c
- 2026-12-07 · Instalada la forma de trabajo con roles, auditores y asesor, adaptada a Java · PR 1
- 2026-12-07 · Repositorio abierto: licencia, README y cuestionarios de la primera tarea · bbcfcde
## En curso
- Dominio terminado y aprobado; falta abrir su PR y que Javier la fusione · carril/dominio
## Falta, por orden
1. `domain/approval` de karpo-fw-go v0.3.0 — fuera del alcance del dominio; se porta cuando el dominio esté fusionado
2. Aplicación, eventos y repositorios en memoria — depende del dominio; aquí se añaden la cancelación y el plazo del contexto, hoy sólo lleva valores
3. Persistencia SQL y su batería de conformidad — depende de la aplicación
4. Serialización JSON y de texto (Money, Date, ValidPeriod, identificadores tipados) — la trae la tarea que incorpore Jackson; cinco sub-casos de prueba de Go esperan aquí
5. Distribución (HTTP), observabilidad y el resto — depende de la persistencia
6. Pasar a JUnit 6 y meter `THIRD-PARTY-NOTICES.md` en el jar — cuando el adaptador de PIT admita JUnit 6 y cuando se publique un artefacto (`BACKLOG.md`)
## Espera a Javier
- Revisar y fusionar la PR del dominio cuando se abra
- Dar por buenas las desviaciones respecto a Go: sin valores cero (ausencia con `Optional`), los `record` validan al construirse, un `null` donde Go tolera nil lanza excepción, sin envolturas de errores, y sin cancelación ni plazo en el contexto
- Dar por buenas las diferencias de texto y Unicode: el JDK 25 usa Unicode 16 y Go 1.27 usa Unicode 17, y las divergencias 18, 19 y 20 (región con espacio, URL que no se vuelve a leer, texto UTF-16 mal formado) son más estrictas que Go
- Decidir si se proponen a karpo-fw-go los dos rechazos que Java ya aplica (`"ES -MD"` y `http://[fe80::1%25ñ]/`); mientras Go no cambie, los dos frameworks discrepan en esos casos
- Decidir antes del primer push si se reescribe la historia de la rama: el commit 46f6088 lleva una ruta local de la carpeta de trabajo y el repositorio es público
## Demo
- `.\mvnw.cmd -q verify` (con JAVA_HOME apuntando a un JDK 25) compila el dominio y pasa sus 419 pruebas con cobertura y falla si baja del 80 %; la mutación se lanza por paquete con PIT
- Todavía no hay aplicación, persistencia ni HTTP que ejecutar
