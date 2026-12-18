# Arquitectura i fluxos

## Abast i estat

El projecte implementa els fluxos d'OptimalLeads. La comunicacio interna
triada es REST; gRPC queda fora de l'abast actual. La implementacio esta en
curs i calen proves d'integracio per verificar-ne el funcionament.

El projecte utilitza les convencions i llibreries de Spring quan aporten
la responsabilitat necessaria. El core comparteix integracions, no substitueix els
frameworks. El pipeline actual encara es propi; no s'ha de confondre amb
el cicle HTTP de Spring MVC ni donar-ne l'adaptacio per acabada.
La [guia practica](GUIA_PRACTICA.md) explica aquest criteri, el recorregut
HTTP i la diferencia entre el mapatge JPA i les migracions Flyway.

Chat i Leads separen els agregats de domini (`Conversation` i `Lead`) de
les entitats JPA (`ConversationEntity` i `LeadEntity`). Els ports de
repositori de l'aplicacio treballen amb el domini i els adaptadors mapegen
entre aquests agregats i la persistencia. El model de taules i les API no
canvien.

Un requisit es centralitzar el limit transaccional de les
escriptures i l'auditoria.
El handler no ha de construir registres d'auditoria ni decidir el commit.
Negoci, auditoria i outbox han de confirmar-se o desfer-se junts dins de
cada transaccio local. Actualment la Unit of Work es crida explicitament
des dels serveis i l'auditoria equivalent encara no esta implementada.

## Peces

- **Chat** persisteix converses i col·loca esdeveniments a la seva outbox.
  Pot publicar a Kafka, RabbitMQ, Azure Service Bus o memoria.
- **Leads** persisteix leads i els seus esdeveniments. Els publica a una
  cua RabbitMQ.
- **Saga** consumeix els dos canals, guarda l'estat per identificador
  d'esdeveniment i crida Analytics i Leads per REST.
- **Analytics** actualitza projeccions consultables a `/snapshot` i guarda
  els identificadors d'esdeveniments processats per evitar duplicats.
- **Core** conte contractes i infraestructura compartida. No conte regles
  de negoci propies de converses o leads.

Cada servei te la seva base de dades logica dins d'un SQL Server local.
Kafka i RabbitMQ tenen volums propis.
Tots els ports publicats es lliguen a `127.0.0.1`, no a totes les interfícies.

## Exemple: crear una conversa

1. `POST /conversations` entra a Chat.
2. `Conversation` genera un event de domini tipat, amb identificador i data.
   El handler desa la conversa; PipelinR notifica el handler de l'event, que
   escriu el missatge `ConversationCreated` a l'outbox en la mateixa transaccio.
   Els events pendents de l'agregat es retiren nomes despres del commit; si
   la transaccio falla, es mantenen a l'objecte i l'outbox fa rollback.
3. Amb la configuracio predeterminada, el dispatcher publica l'event a Kafka
   i marca l'outbox com a publicada.
4. Saga rep l'event, crida Analytics i demana a Leads crear un lead.
5. Leads desa el lead i `LeadCreated` a la seva outbox.
6. Leads publica l'event a RabbitMQ; Saga el fa arribar a Analytics.

La publicacio es **com a minim una vegada**: si es publica i cau el proces
abans de marcar l'outbox, es pot tornar a publicar. Analytics deduplica per
identificador d'event; la creacio de lead des d'una conversa utilitza un
identificador deterministic per poder repetir la peticio. A Chat i Leads, cada
dispatcher reclama l'event amb una actualitzacio condicional dins de la
mateixa transaccio que el marca com a publicat. Una altra instancia no pot
reclamar el mateix event mentre aquesta transaccio es confirma. Si falla la
publicacio, la reclamacio es desfà i l'event queda pendent. Aixo no evita
duplicats si el proces cau despres de publicar i abans de confirmar.
La concurrencia s'ha comprovat amb H2 a Chat i Leads, i tambe amb SQL Server
2022 aillat a Leads, amb un publicador simulat. Encara cal verificar-la entre
processos que comparteixin SQLite. Els altres serveis mantenen el comportament
anterior.

La seleccio del broker de Chat no adapta els consumidors de Saga, que encara
esperen els canals configurats a l'exemple. El mode en memoria no comunica
processos i no es un substitut durable d'un broker.

Els errors tecnics de processament segueixen els reintents i canals
dead-letter: `<topic>.DLT` a Kafka i `<cua>.dlq` a RabbitMQ. Els errors de
validacio tipats es rebutgen cap als mateixos canals sense comptar-los com a
processats; a Kafka s'hi adjunta el detall a una capçalera. Cal inspeccio i
tractament operatiu posterior; no hi ha cap reprocessament automatic
implementat. L'estat de saga es per event.

## Contracte d'errors i dispatch

Chat, Leads i Analytics retornen errors esperables com a `Either` i utilitzen
`ApiResults` per exposar el mateix format HTTP estructurat. `ApiExceptionHandler`
centralitza les excepcions de validacio Jakarta que arriben a la capa web.
Saga no exposa HTTP: els seus consumidors encaminen els errors tipats cap als
canals dead-letter.

Chat, Leads i Analytics envien commands i queries a PipelinR des dels seus
adaptadors HTTP; Saga envia els events rebuts dels brokers al mateix pipeline.
Tots els handlers passen pels behaviors compartits de validacio i logging
configurats a Core. La logica de cada cas d'us resideix al seu handler, sense
façanes de servei d'aplicacio entre l'adaptador i el dispatch.

## Fitxers principals

Cada modul te `pom.xml`, classe `*Application` i `application.yml`.

| Modul | Fitxers i funcio |
|---|---|
| core/application | Commands/queries i behaviors; PipelinR fa dispatch tipat i `RequestPipeline` encadena validacio/logging. |
| core/domain | `Entity`, `AggregateRoot`, `AggregateRootId` i `DomainEvent`: primitives de domini compartides. |
| core/application/port | `UnitOfWork`, `EventOutbox`, `OutboxOperations` i els contractes de repositori: transaccions, events, lectura i escriptura sense dependencia de JPA. |
| core/persistence | `JpaEntityRepository`, `JpaAggregateRepositoryAdapter`, `AggregatePersistenceMapper`, `JpaQuerySpecifications` i `SpringUnitOfWork`: Spring Data, conversio, consultes i transaccions. |
| core/messaging | `EventEnvelope` i `OutboxDispatcher`: format i publicacio d'events amb reintents. |
| core/messaging/port | `MessagePublisher`: contracte de publicacio independent del broker. |
| core/messaging/persistence | `Outbox`, `OutboxEvent`, `OutboxRepository` i `JpaOutboxOperations`: emmagatzematge JPA de l'outbox. |
| core/presentation/http | `ApiExceptionHandler` i `ApiResults`: traduccio d'errors a HTTP. |
| core/mapping | `MappingConfig`: convencions comunes de MapStruct; els mappers concrets de Chat i Leads son als seus serveis. |
| chat | `domain.conversation.Conversation` (creacio amb `create` i rehidratacio amb `restore`), repositori generic del core, persistencia a `infrastructure.persistence.conversation`, servei i API. |
| leads | `domain.lead.Lead`, repositori generic a `core.application.port`; entitat, mapper i configuracio JPA a `infrastructure.persistence.lead`; el CRUD i les consultes son al core generic. |
| analytics | Servei d'ingesta i models de projeccio desacoblats de JPA; repositoris generics i conversions a `infrastructure.persistence`; controlador HTTP a `presentation.http`. |
| saga | Orquestrador i estat de progres de domini; repositori generic, consumidors dels brokers i gateway REST a `infrastructure`. No exposa API HTTP. |

## Estructura enterprise per Chat i Leads

La idea es separar **les regles del producte**, **els casos d'us** i **les
eines tecniques**. La mateixa estructura serveix per Chat i Leads. En els
exemples, `conversation` es l'agregat de Chat i `lead` el de Leads.

Paraules que apareixen als noms de carpetes:

- **Domini (`domain`)**: conceptes i regles del producte. Per exemple, quan
  una conversa es pot tancar o quins estats pot tenir un lead.
- **Aplicacio (`application`)**: les accions que el sistema permet fer:
  crear, modificar o consultar converses i leads.
- **Infraestructura (`infrastructure`)**: els detalls tecnics per desar dades,
  parlar amb Kafka/RabbitMQ o cridar un altre microservei.
- **Presentacio (`presentation`)**: l'entrada HTTP (les API).
- **Port (`port`)**: una interface que diu quina operacio necessita una capa,
  sense obligar-la a dependre de Spring, SQL o d'un altre servei.

Quan una carpeta diu `integration`, `external` o "altre sistema", vol dir
qualsevol cosa fora del microservei actual: per exemple, un altre microservei
cridat per REST. No vol dir necessàriament un servei public d'Internet.

### Estructura aplicada a Chat

Aquest arbre mostra les rutes reals del codi. Els DTO de peticio i resposta
son fitxers independents del controlador; el mapper HTTP tambe te el seu
paquet. Les subcarpetes opcionals nomes s'afegeixen quan hi ha una
responsabilitat concreta que les necessita.

```text
chat/
  ChatApplication.java
  presentation/
    http/
      controller/
      dto/
        request/
        response/
      mapper/
  application/
    port/
    service/
  domain/
    conversation/
      Conversation.java
      ConversationId.java
  infrastructure/
    messaging/
      kafka/
        publisher/
      outbox/
    persistence/
      conversation/
        entity/
        mapper/
        configuration/
```

Leads segueix la mateixa separacio: `domain/lead`, el port generic de `core`
i `application/service`, DTOs i controlador a `presentation/http`, i JPA a
`infrastructure/persistence/lead`. El publicador RabbitMQ va a
`infrastructure/messaging/rabbitmq/publisher`.

### Repositoris de Chat i Leads

Chat i Leads separen els models de domini de les entitats JPA.
Comparteixen `JpaAggregateRepositoryAdapter`; cada servei configura la
conversio dels identificadors i models amb `AggregatePersistenceMapper`.
Analytics i Saga tambe usen el mateix adaptador per als seus estats.

El port generic `AggregateRepository` combina lectura amb specifications i
escriptura, i continua treballant amb el domini. L'adaptador treballa amb
aquest port i amb entitats JPA; el mapper fa les conversions explicitament.
En guardar un agregat existent, actualitza l'entitat recuperada en lloc de
crear-ne una de nova. L'adaptador participa en la transaccio existent o
n'obre una quan es crida directament; la Unit of Work del servei continua
agrupant el negoci i l'outbox en una sola transaccio.

`LeadPersistenceConfiguration` registra el repositori generic com a bean
per a `Lead`; no hi ha adaptador, port ni interficie JPA especifica de Leads.
La configuracio crea explicitament un `SimpleJpaRepository<LeadEntity, String>`
de Spring Data i el connecta al mapper i a l'adaptador. Aixo requereix
configuracio per agregat; no crea automaticament fragments ni metodes de
consulta derivats d'una interficie Spring Data.

Per cercar, `ListLeadsHandler` combina `QuerySpecification<Lead>` amb `and` o
`or`. Es un criteri de consulta d'aplicacio, no una specification JPA ni
una regla de domini. `JpaQuerySpecifications` el tradueix a una
`Specification<LeadEntity>`. El mapper declara els camps de domini
permesos i els seus noms JPA; un camp desconegut provoca un error explicit.
Admet igualtat de text, text contingut sense distingir majuscules, ID,
llista d'IDs i combinacions `and`/`or`. `firstOrDefault` retorna el primer
resultat o un `Optional` buit; sense ordenacio el primer no es deterministic.
Les especificacions per ID utilitzen el mapper per convertir els IDs de
domini i la metadada JPA per trobar el camp identificador. Les llistes
d'IDs buides no retornen resultats.

```java
var spec = QuerySpecification.<Lead, LeadId>byIds(ids).include("notes");
List<Lead> leads = repository.findAll(spec);
```

`include` carrega amb un `LEFT JOIN FETCH` una associacio directa permesa
pel mapper; no accepta camins arbitraris. Les relacions, noms i conversions
cal configurar-los per agregat. Les specifications per ID requereixen un
unic atribut identificador JPA. No tradueix qualsevol lambda o specification
arbitraria. `findPage` pagina a partir de zero i ordena per identificador;
quan hi ha includes carrega primer la pagina i despres les relacions.
`count` i `exists` apliquen els filtres sense carregar les associacions.
Les projeccions SQL de primer resultat, resultat unic, llista i pagina usen
records amb atributs basics directes de l'entitat JPA. No admeten includes
ni conversions automatiques de value objects. Ordenacio configurable,
`AsNoTracking`, `TagWith` i altres tipus i operadors encara no estan
implementats en aquest contracte.

El port d'escriptura ofereix `add`, `update`, `upsert`, operacions de grup i
eliminacio per specification. `save` conserva el comportament d'upsert ja
utilitzat per Leads. `flush` envia els canvis pendents a la BD sense fer
commit i exigeix una transaccio activa; no retorna un recompte de registres
com `SaveChangesAsync` d'EF.

#### Comparacio amb una specification JPA directa

El test `nativeJpaSpecificationMatchesGenericLeadSearch` compara amb les
mateixes dades filtres per nom, etapa i combinacio, incloent-hi `%`, `_` i
`\` literals i una cerca sense resultats. El resultat esperat es el mateix:

1. **Criteris generics actuals:** `ListLeadsHandler` crea un
   `QuerySpecification<Lead>`; el traductor del core crea la specification
   JPA. Application no coneix ni JPA ni `LeadEntity`, i no hi ha adaptador
   especific de Leads. A canvi, cal mantenir els operadors i els mapatges
   de camps implementats al core.
2. **Spring Data directe:** el test compon `Specification<LeadEntity>` i
   crida el repositori `SimpleJpaRepository` configurat per Leads. Spring Data fa la
   consulta sense el nostre traductor. El codi del test nomes mostra la
   consulta d'infraestructura, no una alternativa completa connectada a
   l'API: per fer-la servir des d'Application sense exposar JPA caldria un
   port i una implementacio de consulta especifica, o algun altre contracte
   de criteris.

La comparacio no demostra que les dues opcions cobreixin totes les consultes.
La segona pot aprofitar les capacitats JPA de forma directa; la primera
nomes admet les operacions expressament implementades. Cap de les dues
tradueix automaticament qualsevol consulta arbitraria entre models.

Analytics te el servei a `application/service`, models separats de les
entitats JPA a `domain` i conversions configurades a `infrastructure`.
El servei usa repositoris generics per a converses, leads i events processats.
La projeccio i la marca d'event
processat continuen dins la mateixa transaccio. El DTO d'ingesta conserva el mateix
JSON d'`EventEnvelope` i es converteix al contracte compartit de `core.messaging`
abans d'entrar al servei. La resposta de `/snapshot` es tipada i manté el
JSON existent. Saga no te DTOs HTTP ni controller: rep events amb
`infrastructure/messaging/consumer` i executa l'orquestrador d'aplicacio.
La Saga desa `SagaProgress` mitjancant el repositori generic:
l'orquestrador decideix quan registrar cada estat i el mapper el converteix
a l'entitat JPA. L'aplicacio no necessita coneixer JPA. Cada
registre continua en la seva transaccio local, independent de les crides REST.

| Ruta | Que vol dir |
|---|---|
| `presentation/http/controller` | Rep una peticio web i crida l'aplicacio. |
| `presentation/http/dto/request` i `response` | Contractes JSON d'entrada i sortida, sense lligar-los al controlador. |
| `presentation/http/mapper` | Converteix DTOs HTTP a commands i models de domini a respostes. |
| `core/application/port` | Contractes de repositori compartits que utilitza l'aplicacio. |
| `application/service` | Coordina els casos d'us i les transaccions locals. |
| `domain/conversation` | La conversa i les seves regles, sense JPA ni HTTP. |
| `infrastructure/persistence/conversation` | El codi que desa i llegeix la conversa amb JPA. |
| `infrastructure/messaging/kafka` | El codi que envia o rep missatges de Kafka. |

Un exemple del recorregut per crear una conversa:

```text
POST /conversations
  -> controller rep el JSON
  -> application executa "crear conversa"
  -> domain aplica les regles de Conversation
  -> port AggregateRepository demana desar-la
  -> adaptador generic + mapper + JPA la desen a la base de dades
```

`adapter` es la classe que connecta dues parts; `mapper` converteix les dades
entre el model de negoci i el model JPA. `entity` es la classe JPA que
representa una taula. Aquests noms descriuen funcions diferents, no pas tres
versions de la mateixa classe.

### Separar contracte, API i arrencada?

En aquest projecte es separen aquestes responsabilitats en paquets dins
de cada microservei, no en tres moduls Maven:

| Concepte | On va ara | Que conte |
|---|---|---|
| Contracte HTTP | `presentation/http/dto` | Camps que el client envia i rep en JSON. |
| Implementacio de l'API | `presentation/http/controller` | Rutes HTTP i conversio de peticions en crides a l'aplicacio. |
| Arrencada | `ChatApplication.java` a l'arrel del paquet `chat` | `main()` i configuracio d'inici de Spring Boot. |

El contracte HTTP es nomes la forma publica de les peticions i respostes; no
son les entitats de domini ni les classes JPA. El controlador implementa
l'API utilitzant aquest contracte. La classe `ChatApplication` inicia el
servei i convé mantenir-la a l'arrel del paquet perquè Spring trobi els
components de Chat.

No compartiria per defecte els DTO HTTP entre Chat, Leads i altres serveis:
si canvia una API, compartir classes Java pot obligar a actualitzar-los tots
alhora. Si en el futur un consumidor extern necessita un contracte estable,
es pot publicar l'especificacio OpenAPI o crear un modul de contracte
versionat independentment. Els events Kafka/RabbitMQ també tenen contractes,
pero es defineixen separadament dels DTO HTTP.

Per tant, ara cada servei continua sent un modul Maven executable (`chat`,
`leads`, etc.) i `core` comparteix nomes peces tecniques. Crear moduls Maven
separats per a API, contracte i arrencada afegiria dependències i
configuracio sense aportar prou avantatge avui.

No cal crear totes les subcarpetes opcionals des del primer dia. Per exemple,
`specification` nomes s'omple quan hi ha filtres JPA; `events` quan el domini
genera events propis; i `valueobjects` quan hi ha diversos tipus com IDs,
titol o etapa. `factory`, `policy` o `validator` separats nomes s'afegeixen
si una regla o creacio es prou complexa per necessitar una classe propia.

### Les entitats que pertanyen a una conversa

`ConversationMessage` nomes s'hauria de crear si un missatge te identitat i
comportament propis, pero la conversa continua sent responsable de les seves
regles i del seu cicle de vida. En aquest cas, `ConversationMessage.java` va
al mateix paquet Java que `Conversation.java`. El repositori carrega i desa
la conversa sencera, no cada missatge per separat. Si els missatges han de
tenir repositori i cicle de vida independents, cal valorar si son un agregat
separat.

En Java, posar la classe a `domain.conversation.entity` la situa en un paquet
diferent de `domain.conversation`; els subpaquets no comparteixen l'acces a
les classes internes del paquet. Per a un agregat petit o mitja, tenir les
classes juntes dona una frontera mes clara.

### On van els filtres, les validacions i les specifications?

- **Filtres de cerca** (nom, etapa, pagina): a `application/query`. Son opcions
  que demana qui consulta l'API; un numero de pagina, per exemple, no es una
  regla del producte.
- **Filtre del domini**: nomes si representa una regla reutilitzable del
  producte, independent de l'API i de la base de dades. No cal un paquet
  `domain/.../filters` per cada pantalla.
- **Validacio d'entrada**: a `application/validation` o al DTO HTTP. Comprova
  que la peticio te el format correcte.
- **Regles que sempre han de complir-se**: dins de `Conversation` i les seves
  entitats filles. Si son complexes, poden extreure's a un `validator` o a una
  `specification` de domini. Una specification es una regla amb nom que es
  pot comprovar sense fer una consulta a la base de dades.
- **Specification de Spring Data**: a `infrastructure/persistence`. Tradueix
  criteris a SQL i no ha de sortir d'aquesta capa.

No tots els filtres de consulta han d'anar al domini. La ubicacio depen de si son
parametres d'una consulta, regles del producte o predicats SQL.

Els `value objects` son tipus petits amb validacio pròpia, com un ID o un
titol. Es poden deixar al costat de `Conversation` quan n'hi ha pocs i moure
a `valueobjects/` quan n'hi ha prou per justificar-ho. `create(...)` i
`restore(...)` dins de l'agregat acostumen a ser suficients; una carpeta
`factory/`, `policy/` o `exception/` no es necessaria fins que hi hagi una
responsabilitat que ho demani.

La carpeta `domain/conversation` conté les classes del producte. Les classes
JPA, que representen les taules, van a `infrastructure/persistence`. El
mapper tradueix d'un format a l'altre; l'adapter es la classe que connecta
la interface de l'aplicacio amb Spring Data. JPA acostuma a configurar
classes amb anotacions com `@Entity` i `@Column`.

`ConversationMessage.java` es nomes un exemple per explicar l'estructura:
no s'ha creat i no forma part del model actual.

L'estructura aplicada separa les responsabilitats que ja existeixen. No hem
creat paquets buits per a totes les possibilitats futures. Els tests actuals
es mantenen a cada modul i comproven els comportaments amb H2 i dependencies
simulades; no verifiquen per si sols el funcionament real dels brokers ni de
SQL Server.

Els fitxers de `src/test/java` comproven comportaments concrets amb H2 i
dependències simulades. No verifiquen per si sols el funcionament real
dels brokers ni de SQL Server. Les migracions Flyway s'han de validar
amb SQL Server real abans de considerar fiable un desplegament.
