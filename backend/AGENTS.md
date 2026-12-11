# Backend

Spring Boot 4.1 on Java 21, package `me.t0fig.fintracker`, persistence with
jOOQ. Match the existing code; do not modernize it in passing.

## Layering

- Controller -> service -> repository. Controllers convert DTOs and never
  call a repository. Services take and return model objects, never DTOs; the
  one exception is the CSV restore, which validates each row as a `CsvRowDTO`
  before anything is written.
- Mapping lives on the model and the DTO, for example `Account.toDTO()` and
  `TransactionDTO.toTransaction()`. There is no mapper library.
- An account-owned controller method takes an `Account` parameter.
  `AccountArgumentResolver` reads `{accountId}` from the path and answers 404
  unless the signed-in user owns it. Never use an account id from the client
  before that.
- Every query on user data is scoped by account or owner. A query without
  `ACCOUNT_ID` or `OWNER_ID` in its condition is a tenancy bug.

## Conventions

- Constructor injection into `private final` fields. No field `@Autowired`,
  no `@RequiredArgsConstructor`.
- `@Transactional` from `org.springframework.transaction.annotation` goes on
  the service class, with `readOnly = true` on read-heavy classes and
  per-method overrides where they differ. The CSV and report services are not
  transactional: they render or encrypt outside the transactions of the
  services they call.
- DTOs are records in `model/dto` with snake_case wire names via
  `@JsonProperty`. Dates are `LocalDate`; query parameters take
  `@DateTimeFormat(iso = DATE)`.
- A DTO field that can be `null` needs `@Schema(types = {..., "null"})`, or
  the generated frontend type claims it is always set.
- Validation is Bean Validation on the DTO, with `@Valid` on every
  `@RequestBody`. Rules shared by several DTOs are composed annotations in
  `model/dto/validation` (`@Payee`, `@Memo`, `@Amount`, `@TagName`,
  `@CategoryName`). Lengths match the `varchar(255)` columns, and messages end
  in `!`. Model classes carry no validation, and no other service calls the
  validator.
- Cross-field rules live in the record's factory and throw
  `InvalidInputException`, which maps to 400. Any other
  `IllegalArgumentException` is a 500.
- Not found is `NotFoundException(String.format("X with id %d not found!", id))`,
  left to `ApiExceptionHandler`. Do not translate it in the controller.
- Model classes are Lombok `@Data` classes without persistence annotations.
  Deletes cascade in the schema, not in Java.
- Account-owned controllers live at `/api/v1/accounts/{accountId}/<plural>`.
  POST returns 201 with `Location` and the id as the body, and every resource
  has a `GET /{id}` so the `Location` resolves. PUT and DELETE return 204.
- Repositories are jOOQ classes in `repository`, named `*Queries`, `*Writer`
  or `*Repository`. Filter in SQL with jOOQ `Condition`s, never in Java after
  a broad load.
- "Today" is `Account.today(clock)` or `Repetition.today(clock)`, in the
  owner's zone, never `LocalDate.now(clock)`.
- A write that reads an account's rows to decide what to insert calls
  `AccountLocks.lockUntilCommit(accountId)` first, inside its transaction.
- Money is `BigDecimal` at scale 2, rounded `HALF_UP` where it enters. Never
  `double`.
- Main source has almost no comments. Add one only where it stops a change
  that would silently break something; otherwise prefer a clearer name or a
  small private method.

## Tests

- `*Test` is a unit test, `*IT` an integration test that extends
  `AbstractPostgresIT`, and `*PropertyTest` a jqwik property test. Assertions
  use AssertJ. Names state the behaviour, for example
  `theNoteBecomesTheNameWhenTheNameIsEmpty`.
- `src/test/resources/application.properties` only fills the placeholders of
  the main `application.yml`. Never add a test `application.yml`: it would
  shadow the real one. Its fallback datasource is an unresolvable host on
  purpose, so a `@SpringBootTest` that skips `AbstractPostgresIT` fails
  instead of reaching a local database.
- Scheduling is off in tests (`fintracker.scheduling.enabled=false`), because
  the repetition job writes across every account.
- Dates near today come from the injected `Clock`, fixed in unit tests.
- A known defect gets a JUnit `@Disabled` test of the correct behaviour, never
  a passing test of the broken one. `-PrunDisabled` ignores `@Disabled` and
  must fail exactly those tests.
- Properties assert only what should hold. A defect check over a range is a
  plain JUnit loop under JUnit's `@Disabled`, never jqwik's, because
  `-PrunDisabled` only reaches the JUnit one.
- Gradle on the host and in a container share `build/`. After switching
  between them, run `./gradlew clean` once, or Spotless fails with "All target
  files must be within the project dir".
