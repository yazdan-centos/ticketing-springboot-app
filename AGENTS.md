# Repository Guidelines

## Project Structure

This is a single-module Spring Boot application targeting Java 17. Maven dependencies and build plugins are declared in `pom.xml`.

- Place application code under `src/main/java/org/mapnaom/ticketingspringbootapp/`. Keep Spring components in this package or its subpackages so the entry point, `TicketingSpringbootAppApplication`, discovers them.
- Keep application settings in `src/main/resources/application.properties`. Place Flyway migrations in `src/main/resources/db/migration/` and static web assets in `src/main/resources/static/`.
- Mirror the application package structure under `src/test/java/` for tests.

## Build, Test, and Run

Use the Maven wrapper from the repository root with JDK 17. The commands below use PowerShell. On macOS or Linux, use `./mvnw` in place of `.\mvnw.cmd`.

- `.\mvnw.cmd test` runs the test suite.
- `.\mvnw.cmd clean package` clears previous build output, runs tests, and creates the executable JAR in `target/`.
- `.\mvnw.cmd spring-boot:run` starts the application locally.

For local startup and full-context tests, point `SPRING_DATASOURCE_URL` at a local PostgreSQL database, for example `jdbc:postgresql://localhost:5432/ticketing`. Supply `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD` through the environment. Use a disposable database for tests that apply migrations.

## Coding Style and Naming

Follow the existing Java sources. Use four spaces per indentation level, opening braces on the declaration line, PascalCase for classes, and lowerCamelCase for methods and variables. Keep package names lowercase. The Maven build has no configured formatter or linter.

## Testing Guidelines

Use JUnit Jupiter. Name test classes after the subject, ending in `Tests`. The existing `TicketingSpringbootAppApplicationTests.contextLoads()` checks startup with `@SpringBootTest`. Use plain JUnit tests for behavior that can be exercised without starting Spring. The build sets no minimum coverage percentage.

## Commits and Pull Requests

The repository has no commit history yet. Use short, imperative subjects such as `Add ticket lookup by ID`. In a pull request, describe the behavior change, link any related issue, and report which tests passed. Call out migrations or configuration changes reviewers need to apply.
