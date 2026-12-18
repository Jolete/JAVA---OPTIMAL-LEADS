# Java i Spring Boot, des del principi

## 1. Llenguatge, JDK i JVM

Java es el llenguatge del codi font (`.java`). El JDK es el conjunt d'eines
per desenvolupar-lo: inclou el compilador `javac` i la JVM. El compilador
transforma el codi en fitxers `.class` amb bytecode; la JVM executa aquest
bytecode. El projecte usa Java 25. Si teniu el JDK instal·lat localment,
`java -version` mostra la versio seleccionada.

Una classe agrupa estat i comportament; una `interface` defineix un
contracte. Cada fitxer declara un `package`, que agrupa classes; els
`import` permeten utilitzar tipus d'altres paquets. `<T>` i `<ID>` son
generics: permeten reutilitzar un contracte amb diferents tipus conservant
comprovacions del compilador.

Una anotacio com `@Entity` o `@Transactional` es metadada interpretada
per una llibreria. No es un comentari. Un `record` es una forma compacta
de declarar un objecte per transportar dades.

## 2. Maven i els fitxers del projecte

Maven descarrega les dependencies, compila i executa els tests. Aquest
projecte usa Maven, no Gradle. Tots dos serveixen per gestionar la
construccio, pero tenen configuracions diferents.

- `pom.xml` arrel: identifica el projecte, declara Java 25, Spring Boot
  i els moduls. El seu `packaging` es `pom`: agrupa els moduls.
- `core/pom.xml` i els `pom.xml` dels serveis: dependencies de cada modul.
  La versio de moltes llibreries la gestiona el parent de Spring Boot.
- `src/main/java`: codi font de produccio.
- `src/main/resources`: configuracio i altres recursos de l'aplicacio.
- `src/test/java`: tests automatitzats.
- `target/`: sortida generada per Maven: classes, informes i JAR.
- `.gitignore`: exclou fitxers locals i generats; no crea un repositori Git.
- `.dockerignore`: evita enviar fitxers innecessaris al build de Docker.

`mvn verify` compila els moduls i executa els tests configurats. Maven
descarrega dependencies al repositori local, habitualment
`C:\Users\<usuari>\.m2\repository`. `mvn` executa el Maven instal·lat i
disponible al PATH. El projecte també conte Maven Wrapper:
`mvnw.cmd` per a Windows i `mvnw` per a Linux/macOS. A Windows,
`.\mvnw.cmd verify` descarrega, si cal, i executa Maven 3.9.9, fixat a
`.mvn/wrapper/maven-wrapper.properties`. No instal·la el JDK ni Maven
globalment; conserva la distribucio a la cache de l'usuari.

Un `.jar` es un arxiu que pot contenir classes i recursos. `MANIFEST.MF`
es una de les seves entrades internes i descriu metadades del JAR; no es
el `pom.xml`. El plugin de Spring Boot empaqueta les aplicacions per
executar-les amb `java -jar`.

## 3. Que aporta Spring Boot?

Spring gestiona objectes anomenats *beans* i les seves dependencies.
Per exemple, un servei rep un repositori al constructor. Spring Boot
configura els components habituals a partir de les dependencies i les
propietats; no elimina la necessitat d'entendre'n la configuracio.

Cada aplicacio te una classe `*Application` amb `main` i
`@SpringBootApplication`. El seu `application.yml` configura port,
base de dades i, quan correspon, broker. Les expressions `${VARIABLE}`
llegeixen variables d'entorn; algunes especifiquen valors per defecte.

Un `@RestController` exposa rutes HTTP. Els metodes amb `@GetMapping`,
`@PostMapping`, etc. tradueixen peticions a crides a serveis d'aplicacio.
Les classes de resposta eviten exposar directament els objectes de
persistencia. La validacio compartida usa Jakarta Bean Validation,
amb anotacions com `@NotBlank`.

## 4. JPA, repositoris i transaccions

JPA es una especificacio de persistencia; Hibernate n'es la implementacio
configurada per Spring Boot. `@Entity` identifica una classe persistent,
`@Id` la seva clau i `@Version` ajuda a detectar actualitzacions concurrents.
Spring Data JPA genera implementacions de repositori a partir d'interficies.

`AggregateRepository<A, ID>` combina els ports generics de lectura amb
specifications i d'escriptura; treballa amb agregats i IDs de domini sense
dependre de Spring Data. Chat utilitza una interficie JPA que hereta
`JpaEntityRepository<T, ID>`. Leads registra explicitament
`SimpleJpaRepository<LeadEntity, String>` de Spring Data, sense crear una
interficie de repositori JPA per a `LeadEntity`.

Una transaccio agrupa canvis d'una base de dades. `SpringUnitOfWork` utilitza
`TransactionTemplate`, de Spring, per delimitar una operacio; no fabrica una
transaccio distribuida. Els serveis hi desen l'entitat i l'outbox junts.
`Outbox.add` exigeix una transaccio activa. Si aquesta falla, els dos canvis
s'han de desfer. Els tests del core comproven aquest comportament amb H2.

Els fitxers SQL de `src/main/resources/db/migration` son migracions
versionades de Flyway. Flyway registra les versions aplicades a la base
de dades i aplica les pendents a l'arrencada. El core aporta la migracio
compartida de l'outbox; cada servei aporta les seves taules. Hibernate
usa `ddl-auto: validate`: comprova l'esquema, pero no el modifica.
No modifiqueu una migracio ja aplicada; afegiu-ne una de nova.

## 5. CQRS, validacio i Specifications

CQRS separa peticions d'escriptura (*commands*) i de lectura (*queries*).
El core conte `Request<R>` i els contractes especialitzats `Command<R>`
i `Query<R>`: `R` indica el tipus de resultat. PipelinR resol el
`Command.Handler` per a cada request; les queries tambe son requests amb
resultat tipat. La configuracio Spring registra handlers i middleware.
`RequestPipelineMiddleware` connecta el middleware PipelinR als behaviors
existents: primer `LoggingBehavior` registra tipus i durada sense dades;
despres `ValidationBehavior` comprova anotacions Jakarta i atura la cadena
si hi ha errors.

Chat, Leads i Analytics envien els seus commands i queries a PipelinR; Saga
hi envia els events rebuts dels brokers. Core nomes conte behaviors
transversals i generics (`LoggingBehavior` i `ValidationBehavior`), la
configuracio de PipelinR i el middleware compartit. Els handlers i les regles
de cada cas d'us continuen dins del microservei corresponent. Cada escriptura
manté el seu `UnitOfWork` local; ni mediator ni pipeline creen transaccions
distribuides entre serveis. Els behaviors d'autoritzacio i cache encara no
estan implementats.

Els filtres d'una consulta d'aplicacio descriuen els criteris que demana el
caller. Si un filtre es un concepte reutilitzable del negoci, pot tenir un
tipus pur a `domain/<aggregate>/filters`; no cal duplicar-hi tots els
parametres HTTP. Les `Specification` de Spring Data son una altra cosa:
representen predicats composables de JPA.
`QuerySpecification<Lead>` descriu les operacions admeses sense JPA;
`JpaQuerySpecifications` les tradueix a una consulta sobre `LeadEntity`.
El mapper declara els camps i associacions permesos; el traductor converteix
IDs de domini i pot carregar associacions directes amb `include`. Aixi els
detalls de consultes JPA queden dins de la infraestructura de persistencia.
La paginacio generica comenca a zero i ordena per ID. Les projeccions SQL
admeten records amb atributs basics directes de l'entitat JPA; cache,
ordenacio configurable, `AsNoTracking`, `TagWith` i includes imbricats
encara no estan implementats al contracte generic.
Vegeu la [documentacio oficial de Spring Data JPA 3.5](https://docs.spring.io/spring-data/jpa/reference/3.5/jpa/specifications.html).

## 6. Resultats tipats

Fem servir `Either<L, R>` de
[Vavr](https://docs.vavr.io/): `Left` representa errors i `Right` un valor.
El tipus `Either<List<AppError>, T>` del core permet retornar una llista
d'errors o un resultat. `AppError` distingeix validacio, no trobat,
conflicte i error inesperat; `ApiResults` a `core.presentation.http`
converteix aquest resultat a HTTP.

Els commands i queries de Chat, Leads i Analytics retornen resultats tipats.
La validacio del pipeline crea errors `Left` i no executa el handler; un
recurs inexistent tambe es representa com un error de domini. `Request`
exigeix que cada tipus de peticio defineixi que retorna quan la validacio
falla. Les excepcions tecniques continuen propagant-se: un problema de base
de dades no es transforma silenciosament en un resultat d'exit.

## 7. Jackson i MapStruct: dues responsabilitats

Jackson serialitza i deserialitza JSON. MapStruct genera conversions
entre objectes Java durant la compilacio; no substitueix Jackson ni
la persistencia JPA.

El `pom.xml` arrel configura `mapstruct-processor`, que genera classes
`*MapperImpl` a `target/generated-sources/annotations` dels serveis
amb mappers. No cal escriure aquestes implementacions ni editar-les.
El core conte `MappingConfig`: Spring registra els mappers com a beans
i els camps de desti sense mapatge provoquen errors de compilacio.

Chat i Leads utilitzen aquesta configuracio per a les respostes HTTP.
Chat tambe mapeja la peticio de creacio al command. Els mappers concrets
viuen al servei propietari dels DTO; no es posen al core perque aquest
no ha de dependre de les entitats particulars.
La [guia practica](GUIA_PRACTICA.md) conserva l'exemple manual anterior
i mostra la versio MapStruct per comparar-les.

## 8. Docker i fitxers locals

El `Dockerfile` te dues etapes: Maven compila amb el JDK; despres es copia
el JAR a una imatge amb JRE i s'executa com a usuari no root. `SERVICE`
selecciona quin modul es construeix. `docker-compose.yml` descriu els
contenidors, ports, dependences i volums locals.

`.env.example` es una plantilla sense contrasenyes. `.env` es local i no
s'ha de pujar a Git. `infra/init.sql` crea quatre bases de dades si no
existeixen. Els volums Docker conserven les dades quan s'aturen i
s'eliminen els contenidors; no son una copia de seguretat.

La comanda Docker de compilacio del README elimina el contenidor temporal
amb `--rm`, pero no elimina la imatge descarregada ni els fitxers `target/`.
