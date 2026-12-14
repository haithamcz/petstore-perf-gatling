# petstore-perf-gatling

[![Gatling load test](https://github.com/haithamcz/petstore-perf-gatling/actions/workflows/load-test.yml/badge.svg)](https://github.com/haithamcz/petstore-perf-gatling/actions/workflows/load-test.yml)

Load test for the REST API of the [Petstore demo app](https://github.com/ace-study-group/assignment-qa),
written with the Gatling Java DSL and run with Gradle.

## What the test does

Each virtual user goes through a pet's full lifecycle against `/api/pets`:

1. **List pets**: `GET /api/pets` → 200
2. **Create pet**: `POST /api/pets` with a name and status from `pets.csv` → 201, and saves the new id
3. **Get pet**: `GET /api/pets/{id}` → 200, and checks the name matches
4. **Update pet status**: `PUT /api/pets/{id}` → 200, and checks the status is now "Sold"
5. **Delete pet**: `DELETE /api/pets/{id}` → 200, then `GET` → 404

Users arrive at a rising rate for 10 seconds, then at a steady rate (default 5 per second for 30 seconds),
with 1-second pauses between steps to imitate real use.

The run **fails** if:
- more than 1% of requests fail, or
- the 95th-percentile response time is 500 ms or more.

## Tech stack

| Tool                | Version |
|---------------------|---------|
| Gatling (Java DSL)  | 3.16.1  |
| Gradle (wrapper)    | 9.9.4   |
| Java                | 21      |
| Node.js (to run the API) | 20+ |

## Running locally

Start the API in one terminal:

```bash
app/start-petstore-api.sh
```

This clones the app at a pinned commit and serves its API with json-server on http://localhost:3000.

Run the load test in another:

```bash
./gradlew gatlingRun --simulation petstore.PetStoreSimulation
```

The HTML report is written to `build/reports/gatling/<simulation>-<timestamp>/index.html`.

## Settings

Override any of these with `-D<name>=<value>`:

| Setting            | Default                  | Meaning |
|--------------------|--------------------------|---------|
| `baseUrl`          | `http://localhost:3000`  | Where the app runs |
| `usersPerSec`      | `5`                      | New virtual users per second during the steady phase |
| `durationSec`      | `30`                     | Length of the steady phase, in seconds |
| `maxP95Ms`         | `500`                    | Fail if the 95th-percentile response time reaches this many milliseconds |
| `maxFailedPercent` | `1`                      | Fail if this percentage of requests fail, or more |

For example:

```bash
./gradlew gatlingRun --simulation petstore.PetStoreSimulation -DusersPerSec=20 -DdurationSec=120 -DmaxP95Ms=300
```

## Project structure

```
src/gatling/java/petstore/PetStoreSimulation.java   the simulation
src/gatling/resources/pets.csv                      test data for new pets
app/start-petstore-api.sh                           starts the app's API for testing
.github/workflows/load-test.yml                     CI: starts the API, runs the test, uploads the report
```

## CI

GitHub Actions runs the load test on every push and pull request, and uploads the Gatling HTML report as the
`gatling-report` artifact. You can also run it from the **Actions** tab (**Run workflow**) and choose the users per
second and duration.

GitHub's shared runners aren't a stable environment for absolute performance numbers, so treat CI runs as a
regression check for errors and large slowdowns. Run on dedicated hardware for real capacity testing.
