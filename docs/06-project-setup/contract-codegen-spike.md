# Contract-first code generation spike (Step 6, decision 3)

Date: 2026-12-23. Status: **approved 2026-12-23** — openapi-generator is adopted for Step 7 as recommended below
(wired into the build with the first Step 7 endpoints; nothing is generated in Step 6).

## Question

Can openapi-generator turn the approved contract (`docs/05-api/openapi.yaml`, OpenAPI 3.1, version 1.9.0) into Spring server
interfaces and DTOs that compile and behave correctly on our stack (Spring Boot 4.2.1, Jackson 3, Hibernate Validator)?
Approved fallback if not: hand-written DTOs plus response-vs-spec tests.

## Setup

openapi-generator 7.28.0, generator `spring`, run in Docker against the unchanged spec. Options:

```
useSpringBoot4=true, useJackson3=true, interfaceOnly=true, skipDefaultInterface=true, useTags=true,
useBeanValidation=true, openApiNullable=true, generateJsonSetterNullsAnnotations=true,
optionalNonNullPropertyJsonSetterNulls=FAIL, useRecords=true, useOneOfInterfaces=true, useSealed=true,
documentationProvider=none, annotationLibrary=none, hideGenerationTimestamp=true
```

Output: 15 API interfaces and 225 models. They compiled with zero errors against the project's own `pom.xml`, with one added dependency: `org.openapitools:jackson-databind-nullable:0.2.13`. That library ships a Jackson 3 module, registered through `ServiceLoader`.

## Results (verified by tests run on the real stack)

| Concern | Result |
|---|---|
| Nullable `oneOf: [$ref Money, type: 'null']` | Collapses to a nullable `String` and keeps the `Money` regex. **Handled.** |
| Merge-patch: absent vs `null` vs value | `JsonNullable` gives `undefined` / `[null]` / `[value]`. **Handled.** |
| Constraints inside `JsonNullable<@Pattern String>` | Enforced by Hibernate Validator. **Handled.** |
| Explicit `null` on a non-nullable PATCH field | Rejected (`InvalidNullException`), so it maps to 400. Needs the `FAIL` policy. **Handled.** |
| Undefined fields on serialization | Omitted. **Handled.** |
| `If-Match`, path and query parameters | Generated as required headers and parameters with constraints. **Handled.** |
| SSE (`text/event-stream` AI answer stream) | Generated as `ResponseEntity<AiStreamEvent>`, which cannot stream. **Not handled:** the operation needs a hand-written controller method. |
| Spec validation | Fails only on the missing `info.license.identifier`, the same item Redocly reports; needs `--skip-validate-spec` or a one-line spec fix (spec change needs approval). |
| Warnings | OpenAPI 3.1 support is "beta"; HV000271 deprecation warnings (`@Valid` on the `JsonNullable` container); one deprecated-API note in `AiAssistantApi`. |
| Records | With the `FAIL` null policy, 82 models are generated as classes instead of records. Behaviour is the same. |

## Conclusion and recommendation

The generator handles the case decision 3 was worried about, so the fallback isn't needed. Recommended for Step 7:

1. Add `openapi-generator-maven-plugin` 7.28.0 with the options above. Generate into `target/generated-sources`, never committed, so the spec stays the single source.
2. Exclude the SSE operation from generation; hand-write it with `SseEmitter`, plus a contract test for its frames.
3. Keep our `GlobalExceptionHandler` for the error envelope; `ErrorCodeContractTest` already guards the codes.
4. Add a CI test comparing real responses with the spec for each implemented endpoint.
5. Optional and needs approval: add `info.license.identifier` to the spec so validation can stay on.
