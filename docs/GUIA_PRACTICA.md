# Guia practica: de .NET i Python a Java

## Comparativa de conceptes

| A ETRTO o Python | En aquest projecte Java | Funcio |
|---|---|---|
| `.sln` i projectes `.csproj` | `pom.xml` arrel i `pom.xml` de cada modul | Organitzen compilacio i dependencies. No son equivalents exactes. |
| ASP.NET Core / FastAPI | Spring Boot i Spring MVC | Arrencada de l'aplicacio i endpoints HTTP. |
| Entitats de domini | Classes `Conversation` i `Lead` | Representen estat i regles del negoci. |
| EF Core / SQLAlchemy | JPA, Hibernate i Spring Data JPA | Mapeig d'objectes i accés a SQL. |
| Repositori generic | `AggregateRepository` per al domini; Spring Data per a JPA | El port treballa amb agregats; Spring Data executa les consultes a persistencia. |
| Unit of Work | `UnitOfWork` i `SpringUnitOfWork` | Agrupen els canvis en una transaccio local. |
| FluentValidation / Pydantic | Jakarta Bean Validation | Validacio de peticions i restriccions. |
| MediatR behaviors | `RequestPipeline`, `ValidationBehavior`, `LoggingBehavior` | Cadena transversal reutilitzable; encara no existeix un mediator que descobreixi handlers automaticament. |
| ErrorOr | `Either<List<AppError>, T>` de Vavr | Un resultat pot contenir errors o un valor. Nomes esta aplicat en una lectura d'exemple. |
| Specifications EF | `Specification` i `JpaSpecificationExecutor` | Filtres composables. El suport no es una copia completa de SpecificationEF. |
| Alembic / migracions EF | Flyway | Aplica SQL versionat i registra que ja s'ha aplicat. |
| Swagger / OpenAPI | springdoc-openapi | Genera documentacio de les rutes HTTP. |
| System.Text.Json / Newtonsoft.Json | Jackson | Serialitza objectes a JSON i deserialitza JSON. No es un mapper entre DTO i entitat. |
| Mapster / AutoMapper | MapStruct | Genera els mappers HTTP; els mappers de persistencia de Chat i Leads son manuals. |

Els behaviors d'autoritzacio i cache d'ETRTO encara no estan implementats.
No s'ha habilitat autenticacio en aquesta versio local. No l'exposeu a
Internet ni la considereu preparada per a produccio.

## Criteri: aprofitar Spring, no copiar altres frameworks

OptimalLeads aporta els casos d'us i el flux entre microserveis; ETRTO
aporta una referencia de separacio de responsabilitats i reutilitzacio.
La implementacio ha de seguir les convencions de Java i Spring, no
reproduir cada abstraccio de .NET o Python.

El core encapsula contractes i integracions compartides, pero no ha de
reimplementar funcionalitats que ja resolen les dependencies. Els
controladors, casos d'us i regles particulars continuen al seu servei.
CQRS es pot aplicar separant lectures i escriptures sense un mediator
ni una llibreria d'event sourcing; cap dels dos es obligatori.

Actualment la persistencia, les transaccions, les migracions i OpenAPI
utilitzen llibreries. El pipeline de behaviors encara es propi:
no s'ha substituit pels mecanismes transversals de Spring. Per a futures
adaptacions, els candidats naturals son validacio de metodes amb
`@Validated` i `@Valid`, transaccions amb `@Transactional` o
`TransactionTemplate`, i aspectes de Spring AOP per al logging de casos
d'us. Spring Security i Spring Cache permeten cobrir autoritzacio i cache
si els casos d'us ho requereixen; no estan habilitats actualment.
Cal preservar i provar el comportament abans de substituir el pipeline.

## Recorregut d'una peticio HTTP

Una peticio entra al servidor web integrat i travessa els filtres
configurats. El `DispatcherServlet` de Spring MVC localitza el metode del
controlador; Jackson converteix el JSON en el DTO de peticio.
El controlador crida el servei, que actualment executa el pipeline propi
i, per als canvis que ho requereixen, la transaccio local amb la base de
dades. Spring MVC serialitza la resposta a JSON.

La validacio d'un `@RequestBody` amb `@Valid` es produiria abans d'entrar
al metode del controlador; no s'ha d'assumir que els DTO actuals ja tenen
aquesta configuracio. Ara la validacio Jakarta dels commands es fa des
del pipeline. El `ApiExceptionHandler` compartit tracta les violacions
de constraints; altres errors depenen dels handlers locals o de Spring.
El tractament HTTP d'errors encara no esta completament unificat.

El pipeline de casos d'us no es el pipeline HTTP: Saga tambe el fa servir
en consumir missatges sense cap peticio entrant. Els filtres HTTP no
substitueixen la validacio i les transaccions dels consumidors.

## Taules i migracions: diferencia respecte d'EF Core

Les classes amb `@Entity`, `@Table`, `@Column` i altres anotacions JPA
defineixen el mapatge dels objectes de persistencia a taules i columnes.
Hibernate implementa aquest mapatge i Spring Data JPA genera els
repositoris. Una entitat de domini no ha de portar aquestes anotacions: Chat separa
`domain.conversation.Conversation` de
`infrastructure.persistence.conversation.entity.ConversationEntity`, i
Leads separa `domain.lead.Lead` de
`infrastructure.persistence.lead.entity.LeadEntity`. Els mappers i adaptadors
JPA viuen al mateix subarbre d'infraestructura.

No tenim el mateix circuit automatic que `dotnet ef migrations add`:
les migracions Flyway actuals son fitxers SQL escrits explicitament.
Per afegir o canviar un camp persistent:

1. Actualitzeu l'entitat i el seu mapatge JPA.
2. Afegiu una migracio SQL nova al servei propietari de la taula.
3. Comproveu la migracio amb SQL Server i el comportament afectat.

A l'arrencada, Flyway aplica les migracions pendents i Hibernate comprova
el resultat amb `ddl-auto: validate`. No crea ni actualitza les taules
automaticament. No utilitzeu `ddl-auto: update` com a substitut de les
migracions versionades, ni modifiqueu una migracio ja aplicada.

## CQRS i handlers: que canvia i que no

CQRS significa *Command Query Responsibility Segregation*: separar la
responsabilitat d'escriure de la de llegir. No es una peculiaritat de Java:
a .NET i Python tampoc no exigeix un mediator, dues bases de dades ni
event sourcing. Un mediator es una peca opcional que rep una peticio i
localitza el handler que l'ha de resoldre.

Al Python actual, `chat/application/dto.py` declara dataclasses de commands
i queries; diversos commands tenen un metode `validate()`.
`chat/application/handlers.py` conte handlers que deleguen als casos d'us.
A ETRTO, `CreatePassengerTyreCommandHandler` implementa un contracte
`ICommandHandler` del core i retorna `ErrorOr<PassengerCarTyre>`.
Aquests son exemples dels projectes, no obligacions dels llenguatges.

Amb una metodologia estable de commands, queries i handlers, un mediator
aporta una entrada uniforme (`send(command)`) i un lloc comu on aplicar
politiques. La indireccio no es necessariament un desavantatge: es un
intercanvi entre navegacio explicita i encapsulacio del dispatch.
Spring no impedeix aquest model. La decisio de no afegir-ne un encara
no vol dir que sigui incompatible amb Java ni inferior a serveis directes.
Sobretot, no es pot eliminar aquesta peca sense preservar les garanties
transversals que ens interessen, com transaccions i auditoria.

El Java actual encara segueix aquesta forma:

```text
Controller -> servei -> RequestPipeline -> lambda del cas d'us
```

La lambda es una funcio que es passa al pipeline per executar-la despres
dels behaviors. No hi ha descoberta automatica de handlers.

Una alternativa mes simple sobre Spring, encara no aplicada, seria:

```text
Controller o consumidor -> bean del cas d'us -> repositori
                           ^
                           validacio i transaccio gestionades per Spring
```

Un *bean* es un objecte creat i gestionat pel contenidor de dependencies
de Spring. El controlador rep el cas d'us al constructor: no necessita
resoldre'l per nom ni cridar un `send()` generic. Es poden tenir classes
separades per command/query, serveis de lectura i escriptura, o metodes
ben delimitats. La granularitat es una decisio del projecte.
No cal crear un handler que nomes delega a un altre servei si no aporta
una responsabilitat real. Les queries tambe poden necessitar validacio
de filtres, paginacio i autoritzacio.

## Validacions: entrada, cas d'us, domini i base de dades

No es correcte dir que a Java no es valida el command o el handler.
Podem mantenir la validacio al limit del cas d'us; el que canvia es
el mecanisme que la invoca. Cal distingir quatre nivells:

| Nivell | Exemple | Responsabilitat |
|---|---|---|
| Entrada HTTP | JSON incorrecte o un camp buit | Jackson interpreta JSON; Spring MVC pot activar Bean Validation amb `@Valid`. |
| Cas d'us | ID obligatori o rang de dates coherent | Constraints sobre commands/queries, validacio de metodes o un validador especific. Tambe protegeix entrades des de brokers. |
| Domini | Nom de lead valid o etapa admesa | L'entitat o value object impedeix operacions de negoci invalides. |
| SQL | Clau unica o referencia inexistent | Constraints de la base de dades garanteixen integritat, incloses peticions concurrents. |

A ETRTO, `CreatePassengerTyresCommandValidator` hereta
`AbstractValidator<CreatePassengerTyreCommand>` de FluentValidation.
Expressa regles amb `RuleFor`. A Python, el command de creacio de conversa
te un `validate()` que crida el value object del titol.
A Java, `ChatService.Create` te `@NotBlank` i `@Size(max = 100)`;
actualment `ValidationBehavior` crida explicitament `Validator.validate`.

Jakarta Bean Validation es el contracte de validacio; Hibernate Validator
es la implementacio habitual del starter de Spring Boot. Malgrat el nom,
Hibernate Validator i Hibernate ORM resolen problemes diferents.

Exemple conceptual, no una descripcio dels DTO actuals:

```java
public record CreateConversation(@NotBlank @Size(max = 100) String title) {}
```

Posar anotacions no executa per si sol la validacio. Cal un punt que
l'activi: `@Valid` al body HTTP, validacio de metodes configurada al bean
amb `@Validated`, o una crida explicita a `Validator`.
`@Valid` tambe permet validar objectes imbricats.
Les regles entre camps es poden expressar amb una constraint de classe
personalitzada; les que consulten estat del negoci poden requerir un
servei especific. No s'ha de consultar la base de dades per cada camp
simple ni confiar en una consulta previa per substituir un index unic.

L'objectiu no es eliminar validacions de domini: una peticio pot arribar
per HTTP, Kafka o una altra crida Java. Tampoc no hem de duplicar
constants i regles inconsistents entre capes. Ara mateix la validacio
esta repartida entre commands, serveis i entitats; encara cal revisar-la
abans de considerar-la homogenia.

## Behaviors, filtres i proxies de Spring

Un behavior envolta un cas d'us. Un filtre HTTP envolta una peticio web.
No son equivalents: el consumidor Kafka no passa pels filtres web.

| Necessitat | Mecanisme Spring possible | Estat d'aquest projecte |
|---|---|---|
| Validacio de commands/queries | Bean Validation i validacio de metodes | Bean Validation invocada pel pipeline propi. |
| Transaccio local | `@Transactional` o `TransactionTemplate` | `SpringUnitOfWork` utilitza `TransactionTemplate`. |
| Logging transversal | Aspecte Spring AOP | `LoggingBehavior` propi. |
| Identitat i permisos | Spring Security i seguretat de metodes | No implementat. |
| Cache de lectures i invalidacio | Spring Cache | No implementat. |
| Errors web | `@RestControllerAdvice` | Suport parcial; no cobreix encara un contracte unic. |

AOP significa *Aspect-Oriented Programming*: aplicar comportaments
transversals sense repetir-los a cada metode. En el mode habitual de
Spring, es fa amb un *proxy*, un objecte intermedi que intercepta la crida
al bean. Aixo afecta `@Transactional`, validacio de metodes, cache i altres
interceptors: una crida interna amb `this.metode()` no passa pel proxy.
Una instancia creada manualment amb `new` tampoc no rep automaticament
aquestes interceptacions.

L'ordre de validacio, logging i transaccio s'ha de configurar i provar;
Spring no garanteix per si sol l'ordre de negoci que volem. Amb
`@Transactional`, el rollback per defecte s'aplica a excepcions no
comprovades i `Error`, no a qualsevol resultat d'error retornat.
Retornar un `Either.left(...)` despres d'haver modificat dades no provoca
automaticament un rollback: cal delimitar el cas d'us correctament.

## Configuracions EF Core i mapatge JPA

JPA son les sigles historiques de *Java Persistence API*; actualment el
nom es Jakarta Persistence. API significa *Application Programming
Interface*, el contracte que una llibreria ofereix al codi que la utilitza.
Persistir vol dir guardar dades mes enlla de la vida del proces.
Hibernate ORM implementa aquest contracte i Spring Data JPA facilita els
repositoris. ORM significa *Object-Relational Mapping*: mapatge
entre objectes i dades relacionals.

A ETRTO, `PassengerCarTyreConfiguration` implementa
`IEntityTypeConfiguration<PassengerCarTyre>` i configura taula, columnes,
conversions, relacions, indexs, auditoria i filtre de soft delete.
A Java, Chat i Leads separen els models de domini de les entitats JPA.
Un adaptador generic compartit i els mappers de persistencia connecten
aquests models amb Spring Data.

| Configuracio habitual a EF Core | Equivalent possible a JPA/Hibernate |
|---|---|
| `ToTable` | `@Table` |
| `HasKey` | `@Id`; claus compostes amb `@EmbeddedId` o `@IdClass` |
| `Property`, `IsRequired`, `HasMaxLength` | `@Column`, `nullable`, `length` |
| `HasColumnType("decimal(...)")` | `@Column(precision = ..., scale = ...)` i tipus Java adequat |
| `HasConversion` | `AttributeConverter` i `@Convert` |
| Value object amb diversos camps | `@Embeddable` i `@Embedded` |
| `HasOne`, `WithMany`, `HasForeignKey` | `@ManyToOne`, `@OneToMany`, `@JoinColumn`, etc. |
| `HasIndex` | `@Table(indexes = ...)` i la migracio SQL |
| Token de concurrencia | `@Version`; no implica el mateix tipus SQL que `rowversion` |
| Query filter de soft delete | Funcions de Hibernate o filtres explicits; no es una equivalencia automatica de JPA |

`@Column(length = 255)` descriu capacitat de persistencia: no substitueix
`@Size(max = 100)`, que valida una regla d'entrada. La columna pot admetre
mes caracters que el negoci. Amb `ddl-auto: validate`, declarar un index
a l'anotacio tampoc no el crea: l'ha de crear una migracio.
La validacio d'esquema d'Hibernate no comprova totes les regles,
indexs i constraints; no substitueix una prova de migracio.

Les anotacions no son l'unica alternativa: JPA permet mapatge extern XML.
Separar entitats de persistencia i domini amb un mapper afegeix classes,
pero evita que les regles del negoci depenguin de JPA. Chat ho fa per
mantenir el domini independent; Leads encara no s'ha migrat.

Les notes i missatges actuals utilitzen `@ElementCollection` i taules
auxiliars, no entitats amb identitat propia. `@Version` aporta control
optimista de concurrencia. No hem portat automaticament l'auditoria,
soft delete ni els value objects fortament tipats d'ETRTO a totes les
entitats Java.

## DbContext, Unit of Work i consultes

El concepte mes proxim al context de persistencia d'EF es el
`EntityManager` de JPA. Gestiona entitats i el seguiment de canvis dins
del seu context. Hibernate pot detectar canvis en entitats gestionades
i enviar SQL en fer *flush*, abans d'una consulta quan cal o al commit.
`save()` no significa necessàriament que s'hagi confirmat la transaccio;
*flush* tampoc no es el mateix que commit.

El port generic de domini `AggregateRepository` no depen de Spring ni
`JpaRepository`; defineix operacions sobre agregats. `JpaEntityRepository`,
en canvi, hereta `JpaRepository` i `JpaSpecificationExecutor`, i es limita
a les entitats JPA. Spring genera la implementacio. El wrapper
`SpringUnitOfWork` delega a Spring: no hem implementat un gestor SQL propi.
Les `Specification` componen predicats; paginacio i ordenacio poden usar
`Pageable` i `Sort`, i els fetch plans poden usar `@EntityGraph`.
Aquestes opcions no impliquen que tots els endpoints ja les exposin.

### Requisit: transaccio i auditoria centralitzades

Centralitzar no vol dir que el cas d'us no pugui indicar quines entitats
afegeix, modifica o elimina. Vol dir que no ha de decidir quan fer commit,
ni construir manualment l'auditoria, ni recordar-se de cridar un
`SaveChanges` comu a cada handler.

A ETRTO, `TransactionBehaviour` obre la transaccio, executa el handler,
crida `IUnitOfWork.SaveChangesAsync` i finalment confirma la transaccio.
`ApplicationDbContext.SaveChangesAsync` es el punt que executa la
logica comuna d'auditoria i recull els events. La implementacio
`ApplicationDbContext.Auditing.cs` analitza canvis i crea entrades
`AuditTrail` amb propietat i valors antic/nou, a mes d'actualitzar metadades
i soft delete. No es simplement un log de peticions.

El requisit Java es conservar aquesta garantia, no copiar les crides:

```text
Limit transaccional comu del command
  -> executar el cas d'us i registrar els canvis
  -> persistir dades, auditoria i outbox a la mateixa transaccio local
  -> commit o rollback del conjunt
```

`repository.save(entity)` de Spring Data registra/persisteix o fusiona una
entitat; no equival al `SaveChangesAsync` global d'EF.
Dins d'una transaccio exterior participa en aquella transaccio, pero
sense aquell limit exterior pot acabar confirmant una transaccio propia.
Per tant, un exemple amb `save()` sol no demostra la garantia requerida.
Tampoc no es correcte dir que tot SQL sempre espera al final: Hibernate
pot fer flush abans del commit. La garantia important es l'atomicitat,
no emetre una unica sentencia o fer un unic flush.

Per preservar-la amb Spring cal un limit transaccional compartit i
obligatori per a les escriptures auditables, aplicable tambe a consumidors
i tasques en segon pla. Es pot implementar amb interceptacio/aspectes
de Spring o una altra integracio comuna; no cal un mediator per fer-ho.
Els casos d'us no han de cridar manualment commit ni un servei d'auditoria.
La saga ha de conservar transaccions locals per pas, no obrir-ne una
de distribuida al voltant de totes les crides HTTP.

Cal distingir dues capacitats de llibreria:

- **Spring Data JPA Auditing:** metadades com `@CreatedDate`,
  `@LastModifiedDate`, `@CreatedBy`, `@LastModifiedBy` i `AuditorAware`.
  No aporta per si sol un historial complet de valors antics/nous.
- **Hibernate Envers:** historial de revisions d'entitats auditades.
  Es un candidat per evitar reconstruir el seguiment de canvis, pero
  cal comprovar col·leccions, eliminacions, actor i correlacio. No
  produeix automaticament el mateix model de canvis consolidats per
  agregat que l'AuditTrail d'ETRTO.

L'actor d'una operacio HTTP pot venir de la identitat autenticada; una
operacio de Saga necessita un actor de sistema i context de correlacio
explicit. No podem pressuposar que sempre hi ha una peticio web.
Cal excloure dades sensibles de l'auditoria i definir quines entitats
i operacions s'auditen. Les actualitzacions massives o SQL directe poden
evitar els hooks d'entitat: s'han de prohibir en aquests camins o cobrir
explicitament, no assumir que queden auditades.

**Estat actual:** `SpringUnitOfWork` nomes delimita transaccions i els
serveis l'invoquen explicitament; no tenim encara aquesta auditoria ni
la interceptacio transaccional comuna de commands. No s'han d'interpretar
els exemples simplificats amb `save()` com l'arquitectura final.
La implementacio s'ha de verificar amb creacio, modificacio, eliminacio,
canvis de col·leccions, entrada HTTP i broker, i rollback de dades,
auditoria i outbox. Un resultat de negoci fallit tampoc no ha de deixar
canvis confirmats accidentalment.

Les relacions carregades sota demanda (*lazy*) requereixen atencio al
context de persistencia; carregar-ho tot anticipadament (*eager*) pot
encarir les consultes. Una consulta inicial seguida d'una per cada fila
es el problema N+1. Ni un repositori generic ni un mapper el resolen sols.
Les API han de retornar DTO, no serialitzar grafs JPA indiscriminadament.

### Dos contractes de repositori, dues capes

El projecte separa el contracte que veu el domini de la tecnologia de
persistencia. `QueryableAggregateRepository<A, ID>` ofereix lectura,
specifications i paginacio; `WriteAggregateRepository` ofereix escriptura.
`AggregateRepository` combina els dos contractes. Treballen amb agregats
i IDs tipats (`Lead`/`LeadId`), sense importar Spring. Chat te un port
especific de lectura basica i escriptura; Leads usa `AggregateRepository`.

`JpaEntityRepository<T, ID>` esta a `core.persistence` i esten
`JpaRepository<T, ID>` i `JpaSpecificationExecutor<T>`; Chat el fa servir
amb la seva interficie JPA. Leads registra directament un
`SimpleJpaRepository<LeadEntity, String>` i el connecta a
`JpaAggregateRepositoryAdapter` i `LeadPersistenceMapper`, sense una
interficie JPA especifica de Leads. `JpaQuerySpecifications` tradueix els
criteris; el mapper declara els camps i associacions permesos.

Aquesta separacio evita que Spring Data, `Specification` i les claus de
base de dades apareguin a les API del domini. Els IDs persistits continuen
sent `String` per conservar l'esquema actual, pero els serveis treballen
amb value objects tipats.

### Filtres i altres carpetes per agregat

L'estructura que mostres d'ETRTO (`Entities/Announcements/Filters`,
`Specifications`, `Validators` i `ValueObjects`) es pot traslladar a Java
com a paquets sota l'agregat propietari. Per exemple:

```text
domain/conversation/
  Conversation.java
  ConversationMessage.java       # entitat filla governada per Conversation
  filters/
  specifications/
  validators/
  valueobjects/
```

Les entitats filles que comparteixen invariants i cicle de vida amb
`Conversation` es mantenen al mateix paquet Java que l'agregat root. Aixi
les classes poden utilitzar visibilitat package-private quan conve; Java
considera `domain.conversation.entity` un paquet diferent, no un subpaquet
privilegiat. Si una entitat filla necessita repository i consistencia
independents, cal valorar si hauria de ser un agregat separat.

Els filtres tenen tres nivells, que no s'han de barrejar:

- `application/query/<aggregate>/filters`: criteris d'entrada d'un cas d'us
  de lectura, com nom, etapa, dates, pagina i ordenacio.
- `domain/<aggregate>/filters`: criteris purs nomes si son conceptes del
  domini reutilitzables, independents de la pantalla o protocol HTTP.
- `infrastructure/persistence/<aggregate>/specification`: traduccio dels
  criteris a `Specification<...Entity>` de Spring Data i consultes SQL.

Una `Specification` de domini, si una regla de negoci ho justifica, viu a
`domain/<aggregate>/specifications`; no importa JPA. `validators` del domini
comprova invariants de negoci sense framework. La validacio de format d'un
JSON o de camps obligatoris es responsabilitat del DTO/Bean Validation o de
`application/validation`, no una regla de l'entitat.

Els `ValueObjects` de l'agregat van a `valueobjects`; els tipus compartits
nomes dins del microservei a `domain/shared/valueobjects`. La classe root
governa les entitats filles i el repository desa l'agregat. Les factories
normalment son `create(...)` i `restore(...)` a la mateixa root; una carpeta
`factory` nomes te sentit quan construir l'agregat es prou complex per
necessitar una classe dedicada.

Aixo conserva l'organitzacio per entitat del teu exemple d'ETRTO, pero
adapta les responsabilitats a Java: `JpaEntityRepository` i les
specifications JPA queden a infraestructura, no al domini. Les carpetes
ampliades de Chat i Leads son esquelet; no impliquen que filtres de Chat,
auditoria o soft delete ja estiguin implementats.

Comparant funcionalitats verificades del repositori d'ETRTO:

| Capacitat | Spring Data JPA / Java actual |
|---|---|
| Recuperar, llistar, desar i eliminar agregats | Port generic `AggregateRepository`; no exposa operacions especificament JPA. |
| Persistir i consultar entitats | Chat i Leads configuren `SimpleJpaRepository` de Spring Data amb l'adaptador generic. |
| Filtres composables de Leads | `QuerySpecification<Lead>` admet text, IDs, `and`/`or` i associacions directes permeses; `JpaQuerySpecifications` tradueix a JPA. |
| Paginacio i ordenacio | `findPage` pagina des de zero amb ordenacio per ID; encara no ofereix ordenacio configurable. |
| Includes | Associacions directes permeses al mapper; no una copia del sistema complet d'ETRTO. |
| Projeccions | `projectFirst`, `projectSingle`, `projectList` i `projectPage` seleccionen camps basics amb Spring Data. |
| Upsert i unicitat | `upsert` comparteix la semantica de `save`; la verificacio d'unicitat no esta implementada. |
| Auditoria i soft delete | Pendents a Java; el CRUD generic no els aporta per si sol. |

### Projeccions de lectura: `ProjectTo` i l'equivalent Java

ETRTO exposa `ProjectToFirstOrDefaultAsync`, `ProjectToListAsync` i
`ProjectToPageAsync` al repositori de lectura. La consulta de llista i la
paginada projecten amb Mapster; la implementacio actual de
`ProjectToFirstOrDefaultAsync`, en canvi, carrega el resultat i despres crida
`Adapt<TResult>()`. Per tant, el nom `ProjectTo` no garanteix per si sol que
totes les variants seleccionin nomes columnes del DTO a SQL.

El port generic exposa projeccions SQL a partir de la mateixa specification:

```java
public record LeadSummary(String name, String stage) {}

PageResult<LeadSummary> page =
        leads.projectPage(specification, LeadSummary.class, new PageRequest(0, 20));
```

L'adaptador usa `JpaSpecificationExecutor.findBy(...).as(...)` de Spring
Data. El DTO ha de ser un `record` no buit amb noms i tipus compatibles
amb atributs basics directes de l'entitat JPA. Si els noms o tipus de
domini i persistencia difereixen, encara cal dissenyar el mapatge de la
projeccio; no es converteixen automaticament value objects. Les projeccions
no admeten `include`: les associacions i projeccions imbricades no estan
implementades. Es rebutgen explicitament, no s'ignoren.

MapStruct mapeja objectes en memoria despres de recuperar-los.
No tradueix un mapper a SQL com una projeccio de consulta:
afegir-lo no implementa per si sol els `ProjectTo...` d'ETRTO.
Si falta una operacio compartida, es pot afegir al repositori generic sense
duplicar-la per entitat, comprovant-ne la semantica i les transaccions.

## Evolucio d'esquema: Code First no es auto-update

En un flux habitual d'EF Core, canviem el model, generem una migracio
amb `dotnet ef migrations add`, revisem el resultat i l'apliquem.
Al Python de Chat hi ha infraestructura de SQLAlchemy i Alembic;
son eines diferents, no funcionalitats del llenguatge Python.
Al Java actual, Flyway executa SQL versionat: no dedueix automaticament
les diferencies de les anotacions JPA.

Per exemple, afegir un camp a una entitat existent requereix decidir
també com s'omplira a les files antigues. Afegir de cop un camp
`NOT NULL` sense valor per a les dades existents pot fallar. Un canvi
segur pot requerir primer una columna nullable, emplenar dades i despres
aplicar la restriccio en una altra migracio.

Flyway desa l'historial i checksums a `flyway_schema_history`.
No esborrem aquest historial per ocultar una divergencia i no fem servir
`repair` com a solucio automatica. `validate` d'Hibernate comprova
compatibilitat del mapatge; la validacio de Flyway comprova l'historial
de migracions: comparteixen paraula, no responsabilitat.

Cada servei es propietari del seu esquema. El core comparteix nomes
les migracions comunes, com l'outbox. Una mateixa instancia SQL Server
pot allotjar bases diferents sense compartir les seves taules.
La configuracio Compose ordinaria aixeca una instancia propia; la prova
amb la instancia d'ETRTO va usar bases separades. No es pot assumir que
arrencar el Compose ordinari reutilitzi aquella instancia.

## Jackson, Mapster i MapStruct

Jackson converteix JSON en objectes i objectes en JSON. Es mes proper
a System.Text.Json o Newtonsoft.Json que a Mapster.
Mapster transforma un objecte en un altre; MapStruct es una alternativa
Java que genera aquests mapatges en compilacio.

```text
JSON -> Jackson -> DTO HTTP -> mapatge -> command / cas d'us
entitat -> mapatge -> DTO de resposta -> Jackson -> JSON
```

### Abans: mapatge manual

El DTO de resposta de Chat contenia aquest metode. El conservem nomes
com a exemple formatiu, no com una segona implementacio de produccio:

```java
static ConversationResponse from(Conversation conversation) {
    return new ConversationResponse(
            conversation.getId(),
            conversation.getTitle(),
            conversation.getMessages());
}
```

El controlador cridava
`ConversationResponse.from(service.get(id))`. Cada camp s'havia de copiar
explicitament; oblidar-ne un no sempre produia un error de compilacio.

### Ara: MapStruct amb configuracio comuna

S'utilitza MapStruct als mapatges HTTP de Chat i Leads, i del DTO de
creacio de Chat al seu command. La creacio de l'agregat de domini es
mante al cas d'us per conservar constructors i regles del domini.

```java
@Mapper(config = MappingConfig.class)
public interface ConversationMapper {
    ChatService.Create toCommand(CreateRequest request);

    @Mapping(target = "conversationId", source = "id")
    ChatController.ConversationResponse toResponse(Conversation conversation);
}
```

Els camps amb el mateix nom es mapegen automaticament. La diferencia
entre `id` i `conversationId` s'indica amb `@Mapping`; l'anotacio Jackson
`@JsonProperty("conversation_id")` continua decidint el nom al JSON.
El controlador rep `ConversationMapper` al constructor i crida
`mapper.toResponse(service.get(id))`.

- `core/mapping/MappingConfig.java` comparteix el model de components
  Spring i `unmappedTargetPolicy = ERROR`. Un camp nou al DTO de desti
  que no es pugui mapar fa fallar la compilacio; un camp font que no
  s'exposa intencionadament, com `summary`, no ha de provocar un error.
- El `pom.xml` arrel centralitza la versio i el processador d'anotacions
  `mapstruct-processor`; `core/pom.xml` declara les anotacions MapStruct,
  disponibles tambe als serveis que depenen del core.
- Maven genera `ConversationMapperImpl` i `LeadMapperImpl` a
  `target/generated-sources/annotations` del servei corresponent.

El mapatge entre `ConversationEntity` i `domain.Conversation` es fa amb
`ConversationPersistenceMapper`, escrit a ma. Es una altra frontera:
en llegir, reconstrueix l'agregat; en desar, actualitza l'entitat JPA
gestionada perquè `@Version` conservi el control optimista de concurrencia.
  Son codi Java normal, registrat com a bean Spring. No s'editen ni es
  copien a `src/main/java`.

A diferencia d'un mapper generic per reflexio en execucio, podem llegir
el codi generat i detectar incompatibilitats en compilacio. Aixo no
substitueix provar que el mapatge es semanticament correcte.
Els tests HTTP de Chat i Leads comproven IDs, missatges, notes i etapa;
el test de creacio de Chat tambe verifica que es conserva la correlacio.
No es modifiquen les transaccions ni l'auditoria amb aquest canvi.

## ErrorOr, resultats de negoci i errors HTTP

Son dues responsabilitats diferents:

1. **Resultat del cas d'us:** exit amb valor o error esperable del negoci.
2. **Contracte HTTP:** quin estat, capçaleres i JSON rep el client.

`ErrorOr<T>` resol la primera, no defineix per si sol tot el protocol
HTTP. A Java, la llibreria Vavr ja aporta
`Either<List<AppError>, T>`: `Right` conte el valor i `Left` els errors.
No cal crear una altra implementacio casolana d'ErrorOr. Tampoc no
afirmem que Vavr sigui millor en abstracte: conserva la idea amb una
llibreria que ja tenim.

Un error de negoci esperable pot ser un lead inexistent o una operacio
no permesa pel seu estat. Una caiguda de SQL Server o un error de
programacio es un problema tecnic: no el convertim silenciosament en
"no trobat" ni en una resposta d'exit.

Per al contracte web, la proposta es el suport natiu de Spring:
`ProblemDetail` i RFC 9457, amb contingut `application/problem+json`.
`@RestControllerAdvice` permet centralitzar la traduccio d'excepcions;
`ResponseEntityExceptionHandler` ofereix punts d'extensio per a errors
de Spring MVC. Un resultat `Either` retornat normalment no es una
excepcio: necessita el seu adaptador HTTP, com l'actual `ApiResults`.
Les dues vies han de compartir el mateix contracte.

Exemple del format objectiu, encara no el de totes les respostes actuals:

```json
{
  "type": "urn:optimalleads:problem:lead-not-found",
  "title": "Lead not found",
  "status": 404,
  "detail": "The requested lead does not exist.",
  "instance": "/leads/example-id",
  "code": "lead.not_found"
}
```

`type`, `title`, `status`, `detail` i `instance` son camps estandard.
`code` seria una extensio propia, estable per als clients. Es poden
afegir una llista d'errors de camps i un identificador de correlacio.
No s'han de retornar SQL, traces internes, contrasenyes ni missatges
tecnics sense filtrar.

| Situacio | Criteri HTTP proposat |
|---|---|
| JSON mal format o tipus incompatible | 400 |
| Dades invalides del cas d'us | 422, mantenint el criteri actual |
| Recurs inexistent | 404 |
| Conflicte de negoci o concurrencia conegut | 409 |
| Sense autenticacio / sense permis | 401 / 403, quan s'implementi seguretat |
| Error inesperat | 500 amb detall public segur i registre intern |

L'estat HTTP no substitueix el codi de negoci i no totes les
`IllegalArgumentException` s'han de classificar cegament com a error
del client. Els errors dels filtres de seguretat i els dels consumidors
de brokers tampoc no queden coberts automaticament pel controller advice.

**Estat real:** `LeadService.find` usa Vavr i `ApiResults`; aquest
adaptador nomes exposa la descripcio del primer error.
`ApiExceptionHandler` tracta violacions de constraints, i hi ha
handlers locals i `ResponseStatusException` en altres camins.
Encara no tenim `ProblemDetail` unificat, ni documentacio Swagger i
proves completes d'aquest contracte. La proposta no es una funcionalitat
ja desplegada.

## Configuracio, encapsulacio i verificacio

| Responsabilitat | .NET / Python | Java actual o alternativa |
|---|---|---|
| Composicio de dependencies | Registres DI / factories | Constructors i beans de Spring; `@Configuration` i `@Bean` quan cal configuracio explicita |
| Abast dels objectes | Scoped, transient, singleton / contenidors propis | Beans singleton per defecte; no han de guardar estat mutable d'una peticio |
| Configuracio d'entorn | appsettings, variables / settings | `application.yml` i variables d'entorn |
| Configuracio tipada | Options / models de settings | `@ConfigurationProperties` es una opcio, no una migracio completa ja feta |
| Documentacio de les API | Swagger / OpenAPI de FastAPI | springdoc a `/docs` i especificacio a `/v3/api-docs` |
| Proves manuals | Fitxers `.http` | `Requests/chat.http`, `leads.http`, `analytics.http` i `saga.http` |
| Proves automatitzades | Tests de cada plataforma | Spring Boot Test, H2 i simulacions; cal validar també SQL Server i brokers reals |

El core conte integracions comunes de persistencia, outbox, contractes
i presentacio. No ha de contenir regles particulars de converses o
leads. Swagger s'exposa per API, mentre que les anotacions dels endpoints
i DTO particulars pertanyen al seu servei. Les requests son clients de
prova: no van dins del JAR del core.

Ni Swagger ni `GET /health` certifiquen el flux complet de missatges.
Els health endpoints actuals retornen un estat simple; no demostren
que SQL Server, Kafka i RabbitMQ estiguin operatius.
Les proves d'un canvi transversal han de comprovar tant HTTP com
consumidors, validacio, rollback i contracte d'errors. Les proves de
migracions han de cobrir una base nova i l'evolucio d'una base existent.

## Fonts i mapa de lectura comparativa

Els noms concrets d'ETRTO i Python citats mes amunt provenen d'aquests
fitxers; no d'una equivalencia assumida entre frameworks:

- [Validator FluentValidation d'ETRTO](../../Phyton/projects/etrto-portal-server/src/ETRTO.Application/PassengerTyres/Commands/CreatePassengerTyres/CreatePassengerTyreCommandValidator.cs).
- [Handler i ErrorOr d'ETRTO](../../Phyton/projects/etrto-portal-server/src/ETRTO.Application/PassengerTyres/Commands/CreatePassengerTyres/CreatePassengerTyreCommandHandler.cs).
- [Configuracio EF d'ETRTO](../../Phyton/projects/etrto-portal-server/src/ETRTO.Persistence/Configurations/PassengerCarTyreConfiguration.cs).
- [Behavior transaccional d'ETRTO](../../Phyton/projects/etrto-portal-server/src/ETRTO.Application/Abstraction/Behaviors/TransactionBehaviour.cs).
- [Orquestracio de SaveChanges d'ETRTO](../../Phyton/projects/etrto-portal-server/src/ETRTO.Persistence/Data/ApplicationDbContext.cs).
- [Auditoria de canvis d'ETRTO](../../Phyton/projects/etrto-portal-server/src/ETRTO.Persistence/Data/ApplicationDbContext.Auditing.cs).
- [Commands, queries i validacio de Python](../../Phyton/projects/optimalleads/chat/application/dto.py).
- [Handlers de Python](../../Phyton/projects/optimalleads/chat/application/handlers.py).
- [Agregat de domini de Chat](../chat/src/main/java/com/optimalleads/chat/domain/conversation/Conversation.java).
- [Entitat JPA de Chat](../chat/src/main/java/com/optimalleads/chat/infrastructure/persistence/conversation/entity/ConversationEntity.java).
- [Adaptador generic JPA](../core/src/main/java/com/optimalleads/core/persistence/JpaAggregateRepositoryAdapter.java).
- [Migracio Flyway de Chat](../chat/src/main/resources/db/migration/chat/V2__create_conversations.sql).
- [Pipeline Java actual](../core/src/main/java/com/optimalleads/core/application/RequestPipeline.java).
- [Adaptador HTTP de resultats actual](../core/src/main/java/com/optimalleads/core/presentation/http/ApiResults.java).
- [Documentacio oficial de Problem Details de Spring](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-rest-exceptions.html).

Els enllaços a Python i ETRTO pressuposen les carpetes germanes del
workspace local; no son dependencies de compilacio del projecte Java.
Les guies de Java i Spring i d'arquitectura completen aquesta lectura;
cap llista d'equivalencies certifica per si sola la paritat funcional.

## Llegir un cas d'us

Seguiu la creacio de conversa en aquest ordre:

1. `chat/.../ChatController.java`: rep la peticio JSON de
   `POST /conversations` i crea el command.
2. `chat/.../application/service/ChatService.java`: envia el command al `RequestPipeline` del
   core. El pipeline registra i valida la peticio abans d'obrir la unitat
   de treball. Les operacions de negoci de Chat i Leads, la ingesta i
   consulta d'Analytics, i el processament d'events de Saga passen per la
   mateixa cadena; cada comanda manté la seva transaccio local.
3. `chat/domain/conversation/Conversation.java`: representa l'agregat i les seves regles,
   sense dependre de JPA. `Conversation.create(...)` crea un agregat nou;
   `Conversation.restore(...)` rehidrata un que ja existeix a la base de
   dades. El constructor es privat per obligar a escollir explicitament un
   d'aquests dos cicles de vida.
4. `core/application/port/AggregateRepository.java` defineix el port generic;
   l'adaptador generic i el mapper el connecten a `ConversationEntity` i Spring Data JPA.
5. `core/.../Outbox.java`: desa l'event a la mateixa transaccio.
6. `chat/.../OutboxScheduler.java` i `KafkaOutboxPublisher.java`: publiquen
   els events pendents a Kafka.
7. `saga/.../infrastructure/messaging/consumer/SagaConsumers.java` i
   `saga/.../application/service/SagaOrchestrator.java`: reben l'event i
   coordinen la resta del flux mitjançant `RestSagaGateway`.
8. `analytics/.../AnalyticsService.java`: actualitza les projeccions i
   registra els identificadors ja processats.

Les carpetes `...` de l'exemple corresponen al paquet Java
`com/optimalleads` dins de `src/main/java`.

## Provar les API

Despres de configurar `.env` i arrencar la infraestructura segons el
[README](../README.md), podeu provar el flux amb PowerShell:

```powershell
$body = @{ title = 'Primera conversa'; correlation_id = 'exemple-001' } |
    ConvertTo-Json
$conversa = Invoke-RestMethod -Method Post `
    -Uri 'http://localhost:8101/conversations' `
    -ContentType 'application/json' -Body $body
$conversa

Invoke-RestMethod 'http://localhost:8102/leads'
Invoke-RestMethod 'http://localhost:8103/snapshot'
```

La comunicacio amb brokers es asincrona: el lead i la projeccio poden
trigar uns segons. Si no apareixen, consulteu `docker compose ps` i
`docker compose logs saga chat leads analytics`. No assumiu que una
peticio HTTP correcta implica que tota la saga hagi acabat.

Un titol de conversa pot tenir fins a 100 caracters. La saga hi afegeix
el prefix `Lead from conversation: `, de 24 caracters: per conservar el
titol sencer, Java permet fins a 124 caracters en aquest nom generat.
Els noms introduits manualment continuen limitats a 100 caracters. En
editar un lead generat es pot conservar el nom llarg original, pero un
nom nou torna a estar limitat a 100. Aquesta es una diferencia
intencionada respecte del comportament actual de Python.

Per veure les rutes disponibles i els seus models, visiteu `/docs` al port
de cada API. L'especificacio JSON es a `/v3/api-docs`. Swagger UI permet
enviar peticions, pero no substitueix els tests automatitzats.

Per fer proves manuals des de VS Code, obriu un dels fitxers `.http` de
`Requests/` i seleccioneu **Send Request** damunt de la peticio. Si l'opcio
no apareix, instal·leu l'extensio REST Client. Les variables
`REPLACE_WITH_CONVERSATION_ID` i `REPLACE_WITH_LEAD_ID` s'han de substituir
pels IDs que retornen les peticions de creacio. `saga.http` no crida una API
de Saga: inicia el flux creant una conversa i permet consultar-ne els
resultats a Leads i Analytics.

## Migracions i dades

`infra/init.sql` nomes crea les bases de dades si no existeixen. Despres,
Flyway aplica les migracions de cada servei. Les taules de Chat i Leads
comparteixen una definicio d'outbox al modul core, pero resideixen en
bases de dades diferents. No editeu una migracio ja aplicada: afegiu un
fitxer amb la seguent versio. `validate` fa que Hibernate comprovi que
l'esquema existeix; no l'actualitza.

`docker compose down` atura i elimina els contenidors del projecte pero
conserva els volums. Els volums no s'han d'eliminar per resoldre errors
sense haver entes abans quines dades contenen.

Les contrasenyes inicials de SQL Server i RabbitMQ es configuren quan
s'inicialitzen les seves dades. Canviar-les despres al fitxer `.env` no
canvia automaticament les credencials ja guardades als volums: cal seguir
el procediment d'administracio del servei corresponent.

## Missatges, reintents i consistencia

Un **broker** es un servei que transporta missatges. Kafka els organitza
en topics i particions; un grup de consumidors manté la seva posicio de
lectura. RabbitMQ els distribueix mitjançant exchanges i cues. En aquest
projecte Chat publica a Kafka i Leads publica a RabbitMQ; Saga escolta
tots dos. Son contenidors Java independents dels de Python, encara que
es facin servir els mateixos productes.

Cada missatge te un identificador d'event, el nom de l'event, l'ID de
l'agregat afectat, un `correlation_id` per relacionar operacions i un
`payload` amb les dades. El `correlation_id` ajuda a seguir el flux, pero
no garanteix per si mateix que no es processi un event dues vegades.

L'**outbox** guarda primer l'event en SQL amb el canvi de negoci. Un
publicador el transmet posteriorment i el marca com a publicat. Si
el proces cau entre publicar i marcar, el mateix event pot arribar mes
d'un cop. Per aixo Analytics recorda els IDs ja processats i la creacio
de lead a partir d'una conversa es repetible.

Els camps temporals de l'outbox són `Instant`, que representa un moment
global. A SQL Server s'emmagatzemen a `datetime2(6)` com a UTC: l'anotacio
`@JdbcTypeCode(SqlTypes.TIMESTAMP)` alinea el tipus JDBC amb Flyway, i
`hibernate.jdbc.time_zone: UTC` evita que la zona horaria de la maquina
alteri els valors.

Si un consumidor falla, el broker o la configuracio de Spring torna a
intentar-ho. Despres del limit configurat, el missatge va a un canal de
dead-letter per analitzar-lo. Una **compensacio** es una operacio de
negoci que desfaria o corregiria un pas anterior: no es el mateix que
reintentar, i aquest projecte no implementa compensacions generals.

## Sobre els logs

Un log es una anotacio del que fa l'aplicacio. `docker compose logs saga`
mostra els logs del contenidor de saga. El `LoggingBehavior` del core
registra el nom i el temps de l'operacio, no el contingut de la peticio.
Els errors tecnics s'han de revisar als logs; no s'han d'interpretar com
una operacio completada.

## Limitacions importants

- La paritat funcional amb Python i ETRTO encara no esta certificada.
- Els tests amb H2 no proven SQL Server, Kafka o RabbitMQ reals.
- L'outbox pot tornar a publicar un event despres d'una fallada; els
  consumidors han de ser idempotents.
- La sincronitzacio del dispatcher es local al proces, no distribuida.
- Les cues dead-letter requereixen supervisio i gestio manuals.
- No hi ha autenticacio, autoritzacio ni configuracio de produccio.
- El transport intern gRPC no esta inclos en l'abast triat.
