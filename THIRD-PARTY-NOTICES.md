# Avisos de terceros

`karpo-fw-java` se distribuye bajo GPL-2.0 (véase `LICENSE`). Tres ficheros contienen porciones
derivadas de la biblioteca estándar de Go 1.27.0: son traducciones a Java, modificadas y reducidas,
de partes de los paquetes `net/mail`, `net/url` y `net/netip`, hechas para que `Email` y `URL`
acepten y rechacen exactamente lo mismo que en `karpo-fw-go`. Esas porciones conservan su aviso de
derechos y se distribuyen bajo la licencia BSD de tres cláusulas, cuyo texto íntegro sigue.

## Ficheros derivados

| Fichero | Deriva de |
|---|---|
| `src/main/java/io/github/jhermoso/karpo/fw/domain/vocab/MailAddrSpec.java` | `net/mail` (`src/net/mail/message.go`) |
| `src/main/java/io/github/jhermoso/karpo/fw/domain/vocab/GoUrl.java` | `net/url` (`src/net/url/url.go`) |
| `src/main/java/io/github/jhermoso/karpo/fw/domain/vocab/GoNetip.java` | `net/netip` (`src/net/netip/netip.go`) |

Cada uno lleva en su cabecera las funciones que se tradujeron. Las tablas `*-go.tsv` de
`src/test/resources` son la salida de ejecutar Go, no código derivado.

## Licencia de Go (BSD-3-Clause)

```text
Copyright 2009 The Go Authors.

Redistribution and use in source and binary forms, with or without
modification, are permitted provided that the following conditions are
met:

   * Redistributions of source code must retain the above copyright
notice, this list of conditions and the following disclaimer.
   * Redistributions in binary form must reproduce the above
copyright notice, this list of conditions and the following disclaimer
in the documentation and/or other materials provided with the
distribution.
   * Neither the name of Google LLC nor the names of its
contributors may be used to endorse or promote products derived from
this software without specific prior written permission.

THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
"AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT
LIMITED TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR
A PARTICULAR PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT
OWNER OR CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL,
SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT
LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE,
DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY
THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
(INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE
OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
```
