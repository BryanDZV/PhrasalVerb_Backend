# 🃏 Phrasal Verbs Memory Game (Backend API)

API REST que alimenta un juego web de emparejamiento de cartas para aprender phrasal verbs en inglés (nivel B2). Está pensada para 4 modos de juego (opuestos, sinónimos, traducción y huecos); hoy está implementado el modo de **traducción**.

> **Estado:** en desarrollo. Backend con modelo de datos, creación de partidas, API de cartas, CORS para el frontend y validación de jugadas. Pendiente: resto de modos de juego. El frontend está en un repositorio aparte: [phrasal-verbs-frontend](https://github.com/BryanDZV/phrasal-verbs-frontend).

## 🛠️ Stack

- Java 21
- Spring Boot 4.1 (Web, Data JPA, Validation, Lombok)
- PostgreSQL 16
- Docker y Docker Compose
- Maven
- Tests: JUnit 5, AssertJ y Mockito

## 📋 Requisitos previos

- JDK 21
- Docker Desktop
- Git
- Un IDE para Java (IntelliJ IDEA, VS Code…)

## ⚙️ Configuración

1. Copia la plantilla de variables de entorno:

   ```bash
   cp .env.example .env
   ```

2. Edita `.env` y rellena tus valores:

   | Variable      | Descripción                                                  |
      | ------------- | ------------------------------------------------------------ |
   | `DB_NAME`     | Nombre de la base de datos                                   |
   | `DB_URL`      | URL JDBC (`jdbc:postgresql://localhost:<puerto>/<DB_NAME>`)  |
   | `DB_USER`     | Usuario de PostgreSQL                                        |
   | `DB_PASSWORD` | Contraseña de PostgreSQL                                     |
   | `CORS_ORIGIN` | Opcional. Origen del frontend autorizado por CORS. Si no se define, se usa `http://localhost:3000` |

   El puerto de `DB_URL` debe coincidir con el expuesto en `docker-compose.yml`.

3. Las variables de `.env` deben llegar a Spring como variables de entorno (`application.properties` las lee con `${DB_URL}`, `${DB_USER}`, etc.):

   - **En el IDE:** añádelas en la configuración de ejecución de la aplicación (en IntelliJ: *Run > Edit Configurations > Environment variables*, o con un plugin como EnvFile apuntando a `.env`).
   - **Por terminal:** exporta las variables antes de arrancar:

     ```bash
     set -a && source .env && set +a
     ```

## 🚀 Puesta en marcha

1. Clona el repositorio:

   ```bash
   git clone https://github.com/BryanDZV/phrasal-verbs-backend.git
   cd phrasal-verbs-backend
   ```

2. Levanta PostgreSQL:

   ```bash
   docker compose up -d
   ```

3. Arranca la aplicación:

   ```bash
   ./mvnw spring-boot:run
   ```

   En Windows (PowerShell o CMD): `mvnw.cmd spring-boot:run`

## ✅ Cómo comprobar que funciona

1. En la consola debe aparecer `Started PhrasalgameApplication in X seconds` sin errores de conexión.
2. Al arrancar por primera vez se cargan 6 phrasal verbs de ejemplo si la tabla está vacía.
3. Crea una partida de prueba:

   ```bash
   curl -X POST "http://localhost:8080/api/games?mode=TRANSLATION&pairs=2"
   ```

   Debe devolver un JSON con un `gameId` y 4 cartas.

4. Comprueba CORS simulando una petición desde el frontend (en PowerShell usa `curl.exe`):

   ```bash
   curl -i -X POST "http://localhost:8080/api/games?mode=TRANSLATION&pairs=2" -H "Origin: http://localhost:3000"
   ```

   La respuesta debe incluir la cabecera `Access-Control-Allow-Origin: http://localhost:3000`.

5. Valida una jugada. Cada carta de la respuesta del paso 3 tiene un `id` y un `text`: lee los textos para saber qué dos cartas son pareja (por ejemplo, *take off* y *quitarse*) y envía sus `id`:

   ```bash
   curl -X POST "http://localhost:8080/api/games/<gameId>/moves" -H "Content-Type: application/json" -d '{"firstCardId":"<id carta 1>","secondCardId":"<id carta 2>"}'
   ```

   Debe devolver `{"match":true}` para una pareja y `{"match":false}` para dos cartas de verbos distintos. En PowerShell usa `curl.exe` y escribe las comillas del JSON escapadas (`\"`).

## 🧪 Tests

```bash
./mvnw test
```

En Windows (PowerShell o CMD): `mvnw.cmd test`

`GameServiceTest` prueba la validación de jugadas con cinco casos: dos cartas del mismo verbo, dos cartas de verbos distintos, el mismo id dos veces, una carta que no es de la partida y una partida que no existe. Son tests unitarios: no arrancan Spring ni necesitan PostgreSQL, porque el repositorio se sustituye por un *mock* de Mockito y la partida se prepara a mano en un `InMemoryGameStore`, con un mapa conocido.

## 🧱 Arquitectura

La aplicación sigue una arquitectura en capas. Cada capa tiene una única responsabilidad:

| Capa           | Responsabilidad                                            |
| -------------- | ---------------------------------------------------------- |
| **Controller** | Recibe la petición HTTP, valida los parámetros y delega    |
| **Service**    | Lógica de negocio (elegir verbos, crear y mezclar cartas, validar jugadas) |
| **Repository** | Acceso a la base de datos (Spring Data JPA)                |
| **DTO**        | Objetos con solo los datos que se exponen al cliente       |
| **Exception**  | Excepciones del dominio y su traducción a respuestas HTTP de error |
| **Model**      | Entidades JPA y tipos del dominio                          |

```
src/main/java/com/bryanzavala/phrasalgame/
├── config/       DataLoader, CorsConfig
├── controller/   PhrasalVerbController, GameController
├── dto/          PhrasalVerbCardDto, CardDto, GameDto, MoveRequestDto, MoveResultDto
├── exception/    GameNotFoundException, InvalidMoveException, GlobalExceptionHandler
├── model/        PhrasalVerb, GameMode
├── repository/   PhrasalVerbRepository
└── service/      PhrasalVerbService, GameService, InMemoryGameStore

src/test/java/com/bryanzavala/phrasalgame/
└── service/      GameServiceTest
```

## 🗄️ Modelo de datos

Tabla `phrasal_verb`:

| Columna            | Tipo          | Notas                                                  |
| ------------------ | ------------- | ------------------------------------------------------ |
| `id`               | bigint        | Clave primaria, generada por la BD                     |
| `verb`             | varchar(100)  | Obligatoria y única                                    |
| `translation`      | varchar(1000) | Obligatoria                                            |
| `example_sentence` | varchar(1000) | Obligatoria                                            |
| `opposite_id`      | bigint        | FK a `phrasal_verb(id)`, opcional (relación reflexiva) |

La relación reflexiva `opposite_id` enlaza cada verbo con su opuesto (por ejemplo, *put on* y *take off*). Es `@ManyToOne` con carga `LAZY`.

## 🔄 Flujo de datos: crear una partida

```mermaid
sequenceDiagram
    actor Cliente
    participant Controller as GameController
    participant Service as GameService
    participant Repo as PhrasalVerbRepository
    participant Store as InMemoryGameStore

    Cliente->>Controller: POST /api/games?mode=TRANSLATION&pairs=4
    Controller->>Service: createGame(mode, pairs)
    Service->>Repo: findAll()
    Repo-->>Service: Lista de PhrasalVerb
    Note over Service: Baraja, elige N verbos y crea 2 cartas por verbo con UUID
    Service->>Store: save(gameId, cartaAVerbo)
    Service-->>Controller: GameDto
    Controller-->>Cliente: 201 Created (gameId + cartas)
```

## 🔄 Flujo de datos: validar una jugada

```mermaid
sequenceDiagram
    actor Cliente
    participant Controller as GameController
    participant Service as GameService
    participant Store as InMemoryGameStore
    participant Handler as GlobalExceptionHandler

    Cliente->>Controller: POST /api/games/{gameId}/moves (dos ids de carta)
    Note over Controller: Si el body no es válido responde 400 antes de llegar al servicio
    Controller->>Service: validateMove(gameId, cartaA, cartaB)
    Service->>Store: find(gameId)
    alt La partida no existe
        Service-->>Handler: GameNotFoundException
        Handler-->>Cliente: 404 (ProblemDetail)
    else Mismo id dos veces o carta ajena a la partida
        Service-->>Handler: InvalidMoveException
        Handler-->>Cliente: 400 (ProblemDetail)
    else Jugada válida
        Note over Service: Compara el verbId de las dos cartas
        Service-->>Controller: true o false
        Controller-->>Cliente: 200 con match true o false
    end
```

## 🌐 API

### `GET /api/phrasal-verbs`

Devuelve todos los phrasal verbs (solo `id` y `verb`).

```json
[
  { "id": 1, "verb": "put on" },
  { "id": 2, "verb": "take off" }
]
```

### `POST /api/games`

Crea una partida con cartas mezcladas e IDs aleatorios. Responde `201 Created`.

| Parámetro | Tipo       | Obligatorio | Descripción                                                        |
| --------- | ---------- | ----------- | ------------------------------------------------------------------ |
| `mode`    | `GameMode` | Sí          | Modo de juego. Hoy solo `TRANSLATION`                              |
| `pairs`   | entero ≥ 1 | Sí          | Número de parejas. Si supera los verbos disponibles, se usan todos |

Un parámetro ausente o inválido responde `400`.

Ejemplo: `POST /api/games?mode=TRANSLATION&pairs=1`

```json
{
  "gameId": "a0e1f3fb-4849-4121-9b06-d01ba8cee5d1",
  "cards": [
    { "id": "63e499b2-1a3b-44dc-ba16-4f5a03dfa6b6", "text": "take off" },
    { "id": "201f056c-071a-4d18-870f-ac994d6aaee8", "text": "quitarse" }
  ]
}
```

### `POST /api/games/{gameId}/moves`

Valida una jugada: el jugador elige dos cartas de una partida y el servidor responde si son pareja.

Cuerpo de la petición (JSON, ambos campos obligatorios):

| Campo          | Tipo   | Descripción                    |
| -------------- | ------ | ------------------------------ |
| `firstCardId`  | string | `id` de la primera carta       |
| `secondCardId` | string | `id` de la segunda carta       |

Ejemplo de petición:

```json
{
  "firstCardId": "63e499b2-1a3b-44dc-ba16-4f5a03dfa6b6",
  "secondCardId": "201f056c-071a-4d18-870f-ac994d6aaee8"
}
```

Respuesta `200 OK`:

```json
{ "match": true }
```

`match` es `true` si las dos cartas son pareja (el verbo y su traducción) y `false` si no lo son. Que dos cartas no sean pareja **no es un error**: se responde `200` con `"match": false`.

Errores, con el formato `ProblemDetail` de Spring:

| Código | Cuándo                                                                 | `title`               |
| ------ | ---------------------------------------------------------------------- | --------------------- |
| `400`  | Falta algún campo del cuerpo o el cuerpo no es válido                  | `Error de validación` |
| `400`  | Se envía el mismo id de carta dos veces                                | `Jugada inválida`     |
| `400`  | Alguna de las dos cartas no pertenece a la partida                     | `Jugada inválida`     |
| `404`  | La partida no existe (o se perdió al reiniciar la aplicación)          | `Not Found`           |

Ejemplo de error (`400`, mismo id dos veces):

```json
{
  "title": "Jugada inválida",
  "status": 400,
  "detail": "No se puede seleccionar la misma carta dos veces",
  "instance": "/api/games/a0e1f3fb-4849-4121-9b06-d01ba8cee5d1/moves"
}
```

## 🧠 Decisiones de diseño

### DTOs en lugar de entidades

Devolver la entidad `PhrasalVerb` directamente expondría la traducción y el opuesto (las respuestas del juego), y la relación reflexiva provocaría un bucle infinito al serializar a JSON. Los DTO (`record` de Java) contienen solo lo que el cliente necesita.

```mermaid
flowchart LR
    subgraph Reflexivo ["Serializar la entidad (bucle infinito)"]
        A1["Carta A"] -->|opposite| B1["Carta B"]
        B1 -->|opposite| A1
    end

    subgraph Plano ["DTO plano (201 Created)"]
        A2["CardDto { id, text }"]
    end
```

### IDs temporales para las cartas

Con los IDs de la BD, las parejas de opuestos tenían IDs consecutivos y cualquiera podía deducirlas desde la pestaña *Network* del navegador. Ahora cada carta lleva un **UUID aleatorio**, las cartas se mezclan, y el servidor guarda en memoria la correspondencia `idCarta → idVerbo` bajo un `gameId`. El cliente nunca recibe esa tabla.

### El servidor decide si dos cartas son pareja

Al validar una jugada, el cliente solo envía los ids de dos cartas y el servidor compara el `idVerbo` de cada una. Como cada verbo genera exactamente dos cartas (el verbo y su traducción), dos cartas distintas con el mismo `idVerbo` son siempre ese verbo y su traducción, así que basta con comparar ese valor. Antes de comparar, el servicio descarta las jugadas imposibles: partida inexistente, mismo id dos veces y cartas que no son de la partida.

### Resultado como objeto, no como booleano suelto

La respuesta es `{ "match": true }` en vez de un `true` a secas. Un objeto con nombre se entiende sin mirar la documentación y permite añadir campos más adelante sin romper a los clientes existentes.

### Jugada inválida frente a jugada sin pareja

Son dos situaciones distintas y se responden distinto. Una jugada que no se puede procesar (partida inexistente, mismo id, carta ajena) es un error `4xx`. Una jugada válida cuyas cartas no son pareja es un resultado normal del juego: `200` con `"match": false`.

### Errores centralizados con ProblemDetail

El servicio lanza excepciones del dominio (`GameNotFoundException`, `InvalidMoveException`) sin saber nada de HTTP. Un único `@RestControllerAdvice` (`GlobalExceptionHandler`) las traduce a respuestas con el formato estándar `ProblemDetail`, así los controllers no tienen `try/catch` y el cliente recibe siempre el mismo formato de error. Los mensajes de error no incluyen información que ayude a deducir las soluciones.

### CORS: configuración global y origen por propiedad

El frontend (`localhost:3000`) y la API (`localhost:8080`) son orígenes distintos, así que el navegador solo deja leer las respuestas si la API envía `Access-Control-Allow-Origin`. `CorsConfig` lo configura de forma **global** para `/api/**` (no con `@CrossOrigin` en cada controller), de modo que toda la API queda cubierta con una sola regla. El origen autorizado viene de la propiedad `phrasalgame.cors.allowed-origin`, alimentada por `CORS_ORIGIN` (por defecto `http://localhost:3000`), para poder cambiarlo en producción sin tocar el código. No se usa `*`: solo se autoriza un origen concreto y los métodos `GET` y `POST`.

```mermaid
sequenceDiagram
    participant F as Navegador (localhost:3000)
    participant B as API (localhost:8080)
    F->>B: POST /api/games (Origin: http://localhost:3000)
    B-->>F: 201 + Access-Control-Allow-Origin: http://localhost:3000
    Note over F: El navegador deja leer la respuesta
```

## ⚠️ Limitaciones conocidas

- Las partidas se guardan **en memoria** (`ConcurrentHashMap`): se pierden al reiniciar la aplicación y no caducan.
- El servidor **no recuerda las jugadas anteriores**: los pares acertados no se marcan, así que una misma pareja puede validarse varias veces, y tampoco hay límite de intentos ni noción de partida terminada.
- `spring.jpa.hibernate.ddl-auto=update` se usa **solo en desarrollo**. Para producción se plantea usar migraciones versionadas (Flyway o Liquibase).
- CORS autoriza un único origen (`CORS_ORIGIN`).

## 🗺️ Roadmap

- [x] Entidad `PhrasalVerb` con relación reflexiva
- [x] Repositorio y datos de prueba
- [x] DTOs y endpoint `GET /api/phrasal-verbs`
- [x] Creación de partidas con IDs temporales (`POST /api/games`)
- [x] CORS para el frontend
- [x] Validación de jugadas (`POST /api/games/{gameId}/moves`)
- [ ] Modos Opuestos, Sinónimos y Huecos
- [x] Frontend mínimo en Next.js (repositorio aparte)