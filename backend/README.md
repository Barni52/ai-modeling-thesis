# AIModeling

Spring Boot (Java 25) backend that drives LLM-assisted modeling. Exposes a REST API
under `/api/messages`, `/api/llm` and `/api/sse`, and persists chats to a local SQLite
database (`~/.aimodeling/chats.db`).

## Quick start (clone & run)

1. Install **JDK 25** — e.g. [Eclipse Temurin 25](https://adoptium.net/temurin/releases/?version=25).
   Verify with `java -version` (should report 25). No Maven install needed — the bundled
   `mvnw` wrapper downloads it on first run (internet required the first time).
2. From the project root, start the launcher:
   - **Windows:** double-click `run.bat` (or run it in a terminal)
   - **macOS / Linux:** `./run.sh`
3. The first run creates `src/main/resources/api-keys.txt` from the template and stops.
   Open that file, paste your API key for the provider you want to test, save, then run the
   launcher again.
4. The server starts on **http://localhost:9090**. Confirm it's up — no key needed — at
   <http://localhost:9090/api/llm/models> (lists the providers and which are enabled).

> Prefer the raw command? `./mvnw spring-boot:run` from the project root does the same thing
> (once `api-keys.txt` exists).

## Configuration

**API keys** live in `src/main/resources/api-keys.txt` (Java `.properties` format). It is
git-ignored, so keys are never committed. Copy `api-keys.txt.example` to `api-keys.txt` (the
launcher does this for you) and fill in only the providers you use:

```properties
llm.anthropic.api-key=<your-anthropic-key>
llm.openai.api-key=<your-openai-key>
llm.deepseek.api-key=<your-deepseek-key>
llm.gemini.api-key=<your-gemini-key>
```

The **default provider** for requests that don't name one is also set in `api-keys.txt`
(`llm.default.provider` / `llm.default.model`); the template uses Anthropic so testing works
out of the box. It must be a provider that is enabled and has a key — don't leave it blank.

**Provider toggles** live in `src/main/resources/application.properties`. Anthropic, OpenAI and
DeepSeek are enabled by default; Gemini and Ollama are off:

```
llm.openai.enabled=true
llm.anthropic.enabled=true
llm.deepseek.enabled=true
llm.gemini.enabled=false
llm.ollama.enabled=false
```

If a key is missing for an enabled provider, the app throws `MissingApiKeyException` **at request
time**, naming the property it expected (e.g. `llm.openai.api-key`) — it does not crash at startup.

**Merlin backend** — the modeling tools call a Merlin instance at `merlin.base-url`
(`application.properties`, default `http://localhost:9980/core/rest`). Override it per
environment, e.g. `--merlin.base-url=https://merlin.example.com/core/rest`.

## Build

```bash
./mvnw clean package              # standard executable jar in target/
./mvnw -Pdelivery clean package   # optional: jar named aimodeling.jar with api-keys.txt excluded
```

The server runs on **port 9090** (`server.port`). On first start the SQLite schema is created
automatically (`spring.sql.init.mode=always`, `db/sqlite/schema.sql`) and the database file is
written to `~/.aimodeling/chats.db`.
