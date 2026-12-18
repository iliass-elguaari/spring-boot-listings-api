# Listings API

[![Tests](https://github.com/iliass-elguaari/spring-boot-listings-api/actions/workflows/tests.yml/badge.svg)](https://github.com/iliass-elguaari/spring-boot-listings-api/actions/workflows/tests.yml)

A small REST API for student housing listings, built to learn Spring Boot and PostgreSQL.

## What it does
- `POST /listings` adds a listing (address, monthly rent and bedrooms are all required; `0` is fine but leaving one out gets `400`) and answers `201 Created` with a `Location` header pointing at it, e.g. `/listings/7`. The database picks the id, so an `id` in the body is ignored
- `GET /listings` returns all listings
- `GET /listings?maxRent=1000` returns listings at or under a rent
- `GET /listings?minRent=800&maxRent=1200` returns listings in a rent range (both ends included). `minRent` works on its own too. A `minRent` above `maxRent` gets `400 Bad Request` under `minRent`
- `GET /listings?minBedrooms=2` returns listings with at least that many bedrooms
- Both filters combine: `GET /listings?maxRent=1500&minBedrooms=2`. A negative filter gets `400 Bad Request` in the same error format as below
- `GET /listings?availableBy=2027-01-01` returns listings you can move into by that date. A listing's optional `availableFrom` date (`YYYY-MM-DD`) says when it frees up; no date means available now
- `GET /listings?q=laurier` returns listings whose address contains the text, ignoring case (at most 100 characters)
- All of these combine: `GET /listings?q=rideau&minRent=1000&maxRent=1500&minBedrooms=2&availableBy=2027-01-01&sort=-rent`
- `GET /listings?sort=rent` lists the cheapest first, `sort=-rent` the most expensive first and `sort=newest` the most recently added first. It works with the filters too: `GET /listings?maxRent=1500&sort=-rent`. Any other value gets `400 Bad Request`
- `GET /listings?page=0&size=20` returns one page at a time (size 1 to 100; `page` alone uses 20). Without `page` or `size` every match comes back. Either way the `X-Total-Count` header says how many listings match in total, so a client knows whether there's another page
- Every listing includes `createdAt` and `updatedAt` (ISO 8601, UTC). The server sets them: `createdAt` when the listing is added and `updatedAt` on every edit, and any values a client sends are ignored
- `GET /listings/stats` sums up the matches instead of listing them: `{"count":3,"minRent":900,"maxRent":1400,"averageRent":1083.33}`. It takes the same search filters (`q`, `minRent`, `maxRent`, `minBedrooms`, `availableBy`) and errors as `GET /listings`. With no matches `count` is `0` and the rents are `null`
- `GET /listings/{id}` returns one listing, or `404 Not Found`
- `PUT /listings/{id}` replaces a listing's address, rent, bedrooms and move-in date (same validation as `POST`, so a missing rent is a `400`, not a rent of 0), or `404 Not Found`
- `PATCH /listings/{id}` changes only the fields you send: `{"monthlyRent": 1000}` keeps everything else, and `{"availableFrom": null}` makes it available now. Same validation as `POST`, nothing is saved if any field is wrong, and `id` or the timestamps get `400` since the server owns them
- `DELETE /listings/{id}` removes a listing (`204 No Content`), or `404 Not Found`

## API docs
With the app running, open `localhost:8080/swagger-ui.html` for interactive docs: every endpoint, its parameters and responses, with a "Try it out" button. The raw OpenAPI spec is at `localhost:8080/v3/api-docs`, generated from the code by springdoc so it never goes stale.

## Health check
`GET /actuator/health` answers `{"status":"UP"}` when the app and its database connection are working, and `503` with `DOWN` when they aren't. `/actuator/health/liveness` and `/actuator/health/readiness` are there for hosts like Kubernetes or Render that restart or hold traffic from an unhealthy app. No other actuator endpoints are exposed.

## Errors
Every bad request gets `400 Bad Request` in the same format, with one message per problem, so a client only has to handle one shape:

```json
{ "errors": { "monthlyRent": "monthlyRent cannot be negative" } }
```

| Problem | Example | Key in `errors` |
| --- | --- | --- |
| Missing or too long address (max 200 characters) | `"address": ""` | `address` |
| Missing or negative rent or bedrooms | `"bedrooms": -1`, no `monthlyRent` | `monthlyRent`, `bedrooms` |
| Negative filter or page, or a page size outside 1 to 100 | `?maxRent=-5`, `?size=500` | `minRent`, `maxRent`, `minBedrooms`, `page`, `size` |
| Minimum rent above the maximum | `?minRent=2000&maxRent=1000` | `minRent` |
| Number field that isn't a number | `?maxRent=abc`, `/listings/abc` | `minRent`, `maxRent`, `minBedrooms`, `id` |
| Move-in date that isn't a date | `?availableBy=soon` | `availableBy` |
| Unknown sort (`rent`, `-rent` or `newest`) or search over 100 characters | `?sort=address` | `sort`, `q` |
| PATCH field the server owns, or a value of the wrong type | `{"id": 5}`, `{"bedrooms": "two"}` | the field's name |
| Body that isn't valid JSON | `{"address": ` | `body` |

All of this lives in `ApiErrorHandler`, a `@RestControllerAdvice` shared by every endpoint.

## Front end
A small web page in `src/main/resources/static` lets you browse listings, search by address as you type, filter by max rent, minimum bedrooms and move-in date, sort by rent or newest, see the rent range and average for everything that matches (from `GET /listings/stats`), see when each listing was added, load results 10 at a time, post, edit and delete listings. Validation errors from the API show up under the field they belong to.
- **With the API running**, open `localhost:8080` and it reads and writes the real Postgres database.
- **Live demo:** https://iliass-elguaari.github.io/spring-boot-listings-api/ runs the same page without a server. It switches to demo mode and keeps listings in your browser.

## How it's built
- **Listing**: JPA entity mapped to a Postgres table, with Bean Validation rules on its fields and Hibernate-managed `createdAt` / `updatedAt` timestamps
- **ListingSpecs**: one small JPA Specification per filter (address search, max rent, min bedrooms, move-in date), combined for whichever ones the request uses. Adding a filter is one more method, not another query for every combination
- **ListingRepository**: Spring Data JPA repository that runs those specifications with a `Sort` for the rent order
- **ListingController**: REST endpoints
- **ApiErrorHandler**: turns every kind of bad request into the `errors` format above
- **static/**: plain HTML, CSS and JavaScript front end, served by Spring Boot and deployed to GitHub Pages by a workflow

## Run it
1. Create a Postgres database named `nextroom_practice`
2. `./mvnw spring-boot:run`
3. Open `localhost:8080/listings`

The database connection is read from environment variables, so no real password has to live in the repo. Each one falls back to a local default:

| Variable | Default |
| --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/nextroom_practice` |
| `DB_USERNAME` | `postgres` |
| `DB_PASSWORD` | `postgres` |
| `SHOW_SQL` | `false` (set to `true` to log every SQL query) |

```
DB_URL=jdbc:postgresql://db.example.com:5432/listings DB_PASSWORD=secret ./mvnw spring-boot:run
```

## Tests
Every push and pull request runs the whole suite on GitHub Actions (badge at the top). Locally:

```
./mvnw test
```

No Postgres is needed: the tests run on an in-memory H2 database.
- **ListingControllerTest**: `@WebMvcTest` with a mocked repository, covering every endpoint, validation errors, filters and sorting
- **ListingRepositoryTest**: `@DataJpaTest` that runs the real search, filter and sort queries against H2
- **ListingsApplicationTests**: checks the whole app starts
- **ApiDocsTest** and **HealthCheckTest**: start the app and check the Swagger docs and health endpoints respond, and that nothing else under `/actuator` is exposed

## Stack
Java, Spring Boot, Spring Data JPA, PostgreSQL, Maven
