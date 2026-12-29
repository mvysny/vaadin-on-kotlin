# Research — the VoK dependency stack: Vaadin 25.4, ktorm-vaadin, Javalin, Jetty 12, Karibu-Testing, H2

What the things we don't own actually do. About *them*, never us: a sentence starting "we chose" is
a `D_`. `## R_<slug> — <title>`, one claim per bullet, one provenance marker per claim — **[docs]**,
**[src]**, **[verified <date>, <version>]**, **[unverified]** (a hypothesis; a design built on it
says so). A claim is earned by its provenance, or by having cost real work to find out. Checked
against the versions pinned in `gradle/libs.versions.toml`; a version-sensitive claim names the
version it was seen on. Cite by slug, `R_<slug>`, never by position;
`grep '^## R_' design/research.md` is the index. The first entry is the ruler.

---

## R_pinned_deps — Catalog coordinates: the traps and the deliberate lags

- **karibu-dsl publishes two artifacts at one version.** `karibu-dsl` and `karibu-dsl-v23` are both at 2.6.0, so the version number does not tell them apart — the name is the only thing that does, and VoK wants the plain one. **[verified 2026-09-15, Maven Central]**
- **Karibu-Testing has no `-v25` artifact.** `com.github.mvysny.kaributesting:karibu-testing-v25` resolves to nothing at all, not to an old version; the `-v24` id is a historical holdover and 2.6.x onwards supports Vaadin 25. Newest is 2.8.0. **[verified 2026-12-04, Maven Central]**
- **Javalin 7 registers routes only inside `Javalin.create { }`**, through `config.routes`: `Javalin.createStandalone()`, `app.routes { }` and `app.get(...)` on a built instance are gone. **[verified 2026-11-18, 7.2.4]**
- **Javalin 7 depends on Jetty 12's `ee10` stack**: `jetty-server`, `jetty-ee10-servlet` and `jetty-ee10-websocket-jetty-server`, under the groups `org.eclipse.jetty`, `org.eclipse.jetty.ee10` and `org.eclipse.jetty.ee10.websocket`; the last pulls in `jetty-ee10-annotations`, `-plus`, `-webapp`, the CDI API and asm. **[verified 2026-11-18, 7.2.4 POM]**
- **`Javalin.create { }.javalinServlet()` needs no Jetty on the classpath.** Without Jetty's `JettyWebSocketServlet` it returns a plain `JavalinServlet`; `create` wraps a `JettyServer` but touches no Jetty class until `start()`. **[verified 2026-11-18, 7.2.4 on javalin + slf4j-api + kotlin-stdlib + servlet-api alone]**
- **A Javalin that is created but never started logs a warning** five seconds later, from a thread `create` spawns, unless `config.startup.startupWatcherEnabled = false`. **[src, 7.2.4 `JettyServer`]**
- **Javalin 7's `ApiBuilder.crud` takes the full path, ending in a path parameter** (`/rest/person/{id}`), and throws `IllegalArgumentException` on anything shorter. **[src, 7.2.4 `ApiBuilder`]**
- **Jetty 12 ships parallel `ee10` and `ee11` namespaces** over one core, and the namespace must match across every Jetty artifact: `jetty-ee10-webapp` goes with `jetty-ee10-websocket-jakarta-server`, never with an `ee11` sibling. `ee10` is Jakarta EE 10 / Servlet 6.0. **[docs]**
- Vaadin 25.1.5 runs under Jetty's `ee10` environment. Vaadin's docs state no minimum Servlet version, so this is observation rather than a documented guarantee. **[unverified]**
- **ktorm-vaadin 0.2 is the newest release**, and brings ktorm-core, ktorm-support-postgresql and Hibernate-Validator transitively. **[verified 2026-11-18, Maven Central]**
- **Flyway 13.15.0 is verified only up to H2 2.5.252**; on 2.6.260 it logs a WARN at startup and migrates normally. **[verified 2026-12-29, flyway-core 13.15.0 + H2 2.6.260]**
- Bean Validation constrains a *getter*, so annotations sit on an interface's `@get:` accessors and Hibernate-Validator reads them there — which is why a ktorm entity, being an interface, validates at all. **[docs]**

## R_ktorm_vaadin — What ktorm-vaadin adds on top of ktorm

- It supplies the Vaadin seam over ktorm: `Table<E>.dataProvider` / `EntityDataProvider`, `EntityToIdConverter`, and the filter components `FilterTextField`, `DateRangePopup`, `NumberRangePopup`, `BooleanFilterField`, `EnumFilterField`. **[verified 2026-09-15, ktorm-vaadin 0.2]**
- `db { }` wraps ktorm's `useTransaction` and exposes `database` and `transaction` on a `KtormContext` receiver; `ActiveEntity<E>` adds `save()` / `create()` / `delete()` to an entity, and `Table<E>.deleteAll()` to a table. **[verified 2026-09-15, ktorm-vaadin 0.2]**
- A ktorm `Entity<E>` is a JDK dynamic proxy backed by a `LinkedHashMap`, so a reflection-based serializer finds no fields on it; `Entity.properties` reports exactly the properties that were assigned, which is how a partial update tells "set to null" from "absent". **[src]**
- `ilike` lives in `ktorm-support-postgresql`, yet emits SQL that H2 accepts too — so the Postgres support module is not Postgres-only in practice. **[unverified]**
- **H2 folds unquoted identifiers to upper case** unless the URL carries `DATABASE_TO_UPPER=FALSE`; ktorm quotes its identifiers, so without that flag a quoted `"Person"` fails to match a Flyway-created `PERSON`. **[docs]**

## R_v_herd — How v-herd.app builds and starts the demo, and what memory it takes

- **v-herd.app never reads the `Dockerfile`.** It builds with herokuish and the Heroku Gradle buildpack, out of the root `Procfile`, `system.properties` and `gradlew`. Its user guide is https://mvysny.github.io/shepherd-traefik/user/. **[docs]**
- **The Gradle buildpack runs `stage` only if `./gradlew tasks --all` prints a line matching `^stage($| )`**, which is a root-project task: a subproject's prints as `vok-example-crud:stage` and goes unseen. For a framework it can't identify, its fallback is `stage` anyway. **[src, heroku-buildpack-gradle v51 `bin/compile`]**
- **herokuish runs a `Procfile` line as `exec $(eval echo <line>)`**, with no shell: the line is word-split, its quotes are consumed, so one environment variable carries one JVM flag at most. It skips lines starting with `#`. **[src, herokuish `include/procfile.bash`]**
- The JDK layer's `.profile.d` sets `JAVA_TOOL_OPTIONS` to `-XX:MaxRAMPercentage=80.0` (it looks only for cgroup v1's limit file); an `-Xmx` on the command line overrides it. **[src, heroku-buildpack-jvm-common `opt/jvmcommon.sh`]**
- **Inside a 256–512 MB cgroup the JVM picks the Serial GC**, because it doesn't count as a server-class machine. So setting `-XX:+UseSerialGC` saves nothing there. **[verified 2026-12-04, Temurin 21.0.11]**
- **The demo needs about `-Xmx` + 170 MB of cgroup memory.** Off-heap, the JVM commits about 130 MB (metaspace 51, code 21, symbols 19, CDS 13), and glibc's malloc adds 15–30 MB on top. The live heap after a full GC is about 25 MB. With the heap pre-touched (`-Xms` = `-Xmx`, `-XX:+AlwaysPreTouch`) and the UI plus REST under load, the cgroup peaked as follows. In 256 MB: OOM-killed at `-Xmx200m` while starting and at `-Xmx128m` on the first UI request. In 384 MB: 371 MB at `-Xmx200m`. In 400 MB: 367 MB at `-Xmx180m`, 353 MB with `MALLOC_ARENA_MAX=2` added, and 333 MB at `-Xmx160m` with `MALLOC_ARENA_MAX=2`. **[verified 2026-12-04, Temurin 21.0.11, Vaadin 25.3.7, `podman --memory`, 8 visible CPUs]**
