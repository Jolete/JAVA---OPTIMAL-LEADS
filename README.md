# OptimalLeads Java

Versio en construccio d'OptimalLeads amb Java 25 i Spring Boot, amb el seu
propi codi, contenidors, ports, volums i bases de dades.

> **Estat:** implementacio i comprovacions en curs. No es pot considerar
> completament verificada fins que les proves necessaries hagin passat.

## Estructura

| Carpeta | Responsabilitat |
|---|---|
| `core` | Contractes i infraestructura comuna: repositori, transaccio, validacio i outbox. |
| `chat` | Converses i publicacio d'esdeveniments amb broker configurable. |
| `leads` | Leads i publicacio d'esdeveniments a RabbitMQ. |
| `analytics` | Projeccions de lectura actualitzades a partir d'esdeveniments. |
| `saga` | Consumeix els dos brokers i coordina Leads i Analytics per REST. |
| `infra` | Inicialitzacio de les bases de dades locals. |
| `docs` | Guies formatives i decisions d'arquitectura. |
| `Requests` | Peticions `.http` per provar manualment les API des de VS Code. |

## Preparacio de l'entorn local

Cal Docker Desktop en marxa. Podeu obrir aquesta carpeta com a projecte
independent a VS Code.
Des de la terminal PowerShell situada en aquesta carpeta Java:

```powershell
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
```

Editeu `.env` i definiu `SQL_PASSWORD` i `RABBIT_PASSWORD`; escolliu
contrasenyes propies i no compartiu aquest fitxer. SQL Server exigeix una
contrasenya forta. El fitxer `.env` esta ignorat per Git.

```powershell
docker compose up --build -d
docker compose ps
docker compose logs -f
```

`up` construeix les imatges necessaries i arrenca els contenidors en segon
pla. `ps` mostra el seu estat; `logs -f` segueix els registres fins que
premeu Ctrl+C. Aturar la visualitzacio no atura els serveis.

| Component | Adreca local |
|---|---|
| Chat | http://localhost:8101/health |
| Leads | http://localhost:8102/health |
| Analytics | http://localhost:8103/health |
| RabbitMQ, consola | http://localhost:15673 |
| Kafka | `localhost:19092` |
| SQL Server | `localhost:11433` (SSMS: `localhost,11433`) |

El port de SQL Server es publica nomes a les loopback locals IPv4 i IPv6;
no s'exposa a la xarxa. A SSMS, separeu el nom del servidor i el port amb
una coma. Les URLs i JDBC fan servir dos punts segons el seu format.

## Configuracio de Chat

Chat selecciona la persistencia amb `CHAT_PERSISTENCE_PROVIDER`:

| Valor | Persistencia | Configuracio |
|---|---|---|
| `sqlserver` (per defecte) | SQL Server | `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD` |
| `sqlite` | Fitxer SQLite | `DATABASE_URL`, per exemple `jdbc:sqlite:C:\dades\chat.db` |
| `memory` | H2 en memoria | No requereix credencials ni fitxer; les dades desapareixen en aturar el proces |

La conversa i l'outbox sempre utilitzen la mateixa base i transaccio.
SQLite utilitza una sola connexio per proces; no esta pensat com a base
distribuida per a multiples instancies. Un proveidor desconegut impedeix
l'arrencada en lloc de triar-ne un altre.

El broker se selecciona amb `CHAT_MESSAGING_PROVIDER`:

| Valor | Configuracio |
|---|---|
| `kafka` (per defecte) | `KAFKA_BOOTSTRAP_SERVERS`, `CHAT_TOPIC` |
| `rabbitmq` | `RABBIT_HOST`, `RABBIT_PORT`, `RABBIT_USER`, `RABBIT_PASSWORD`, `CHAT_QUEUE` |
| `azure-service-bus` | `AZURE_SERVICE_BUS_CONNECTION_STRING`, `CHAT_QUEUE` |
| `memory` | Missatges guardats nomes dins del proces; no els rep cap altre servei |

No deseu credencials als fitxers versionats. L'outbox reintenta els events
pendents; l'entrega es com a minim una vegada, no exactament una vegada.
La deduplicacio amb `event_id` continua sent responsabilitat del consumidor.
Chat i Leads reclamen cada event amb una actualitzacio condicional transaccional;
les proves de concurrencia utilitzen H2. La de Leads tambe s'ha executat amb
SQL Server 2022 aillat i un publicador simulat; no s'han verificat processos SQLite.
Azure Service Bus rep l'`event_id` com a `messageId`; la deduplicacio del
broker nomes s'aplica si esta habilitada a la cua.

El `docker-compose.yml` actual continua arrencant Chat amb SQL Server i
Kafka. Canviar el broker de Chat no reconfigura Saga automaticament:
el flux complet entre serveis amb altres brokers encara esta pendent.

La saga s'executa com a consumidor en segon pla; no disposa d'una API
publicada. La documentacio interactiva de cadascuna de les tres API es
troba a `/docs` del seu port, i l'especificacio OpenAPI a `/v3/api-docs`.
Per aturar aquest conjunt sense esborrar els volums de dades:

```powershell
docker compose down
```

No utilitzeu `docker compose down -v` si voleu conservar les dades.
La configuracio es nomes de desenvolupament: inclou l'usuari administrador
de SQL Server i confia en el certificat local.

## Compilacio i tests

Amb JDK 25, des de la carpeta Java, podeu utilitzar el Maven Wrapper:

```powershell
java -version
.\mvnw.cmd verify
```

Si `java -version` no mostra la versio 25, instal·leu un JDK 25 i
seleccioneu-lo per a la sessio actual de PowerShell, substituint el cami
pel de la vostra instal·lacio:

```powershell
$env:JAVA_HOME = "C:\cami\al\jdk-25"
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
java -version
```

`JAVA_HOME` indica a Maven quin JDK ha d'utilitzar; el canvi anterior no
modifica la configuracio permanent de Windows.

El Wrapper descarrega Maven 3.9.9 si encara no el teniu a la seva cache.
No cal instal·lar Maven globalment. `mvnw.cmd` es el llancador de Windows;
`mvnw` es el de Linux/macOS, i `.mvn/wrapper/maven-wrapper.properties`
fixa la distribucio que utilitzen. Cal connexio la primera vegada per
descarregar Maven i les dependencies.

Si ja teniu Maven instal·lat i disponible al PATH, tambe podeu executar:

```powershell
mvn verify
```

Alternativament, des d'aquesta carpeta amb Docker:

```powershell
docker run --rm --mount "type=bind,source=${PWD},target=/workspace" --workdir /workspace maven:3.9-eclipse-temurin-25 mvn -B verify
```

La primera execucio descarrega imatges o dependencies. Els tests H2 no
substitueixen la validacio d'integracio amb SQL Server, Kafka i RabbitMQ.

Les proves optatives de Chat executen Kafka i RabbitMQ reals en contenidors
temporals propis. Amb Docker disponible, activeu-les amb:

```powershell
$env:RUN_BROKER_INTEGRATION_TESTS = "true"
.\mvnw.cmd -pl chat -am test
Remove-Item Env:\RUN_BROKER_INTEGRATION_TESTS
```

SQLite tambe te una prova amb fitxer real. Azure Service Bus es prova amb
un client simulat; aquestes proves no verifiquen SQL Server ni Azure reals.

Consulteu la [guia de Java i Spring](docs/JAVA_I_SPRING.md) i
la [guia d'arquitectura](docs/ARQUITECTURA.md). La
[guia practica](docs/GUIA_PRACTICA.md)
recorre el flux d'una conversa. Les peticions HTTP manuals són a
`Requests/`; consulteu la guia practica per saber com executar-les.
