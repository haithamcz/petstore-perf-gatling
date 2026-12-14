package petstore;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.*;

import io.gatling.javaapi.core.ChainBuilder;
import io.gatling.javaapi.core.FeederBuilder;
import io.gatling.javaapi.core.ScenarioBuilder;
import io.gatling.javaapi.core.Simulation;
import io.gatling.javaapi.http.HttpProtocolBuilder;

/**
 * Load test for the Petstore REST API (/api/pets).
 *
 * <p>Each virtual user goes through a pet's full lifecycle: list pets, create a pet from
 * pets.csv, read it back, update its status, delete it and check it's gone. Users arrive at a
 * steady rate after a short ramp-up, and the run fails if the assertions at the bottom aren't met.
 *
 * <p>All settings can be overridden with system properties, see the README.
 */
public class PetStoreSimulation extends Simulation {

    private static final String BASE_URL = System.getProperty("baseUrl", "http://localhost:3000");
    private static final double USERS_PER_SEC = Double.parseDouble(System.getProperty("usersPerSec", "5"));
    private static final int DURATION_SEC = Integer.parseInt(System.getProperty("durationSec", "30"));
    private static final int MAX_P95_MS = Integer.parseInt(System.getProperty("maxP95Ms", "500"));
    private static final double MAX_FAILED_PERCENT = Double.parseDouble(System.getProperty("maxFailedPercent", "1"));

    private static final int RAMP_UP_SEC = 10;

    private final FeederBuilder<String> pets = csv("pets.csv").random();

    private final HttpProtocolBuilder httpProtocol = http
            .baseUrl(BASE_URL + "/api")
            .acceptHeader("application/json")
            .contentTypeHeader("application/json")
            .userAgentHeader("petstore-perf-gatling");

    // A JSON body built from the feeder values; jsonStringify() quotes and escapes them.
    private static final String PET_JSON =
            "{\"name\": #{name.jsonStringify()}, \"status\": #{status.jsonStringify()}}";
    private static final String SOLD_PET_JSON =
            "{\"name\": #{name.jsonStringify()}, \"status\": \"Sold\"}";

    private final ChainBuilder listPets = exec(
            http("List pets").get("/pets")
                    .check(status().is(200)))
            .pause(1);

    private final ChainBuilder createPet = feed(pets)
            .exec(http("Create pet").post("/pets")
                    .body(StringBody(PET_JSON))
                    .check(status().is(201), jsonPath("$.id").saveAs("petId")))
            .pause(1);

    private final ChainBuilder getPet = exec(
            http("Get pet").get("/pets/#{petId}")
                    .check(status().is(200), jsonPath("$.name").isEL("#{name}")))
            .pause(1);

    private final ChainBuilder updatePet = exec(
            http("Update pet status").put("/pets/#{petId}")
                    .body(StringBody(SOLD_PET_JSON))
                    .check(status().is(200), jsonPath("$.status").is("Sold")))
            .pause(1);

    private final ChainBuilder deletePet = exec(
            http("Delete pet").delete("/pets/#{petId}")
                    .check(status().is(200)),
            http("Get deleted pet").get("/pets/#{petId}")
                    .check(status().is(404)));

    private final ScenarioBuilder petLifecycle = scenario("Pet lifecycle")
            .exec(listPets, createPet, getPet, updatePet, deletePet);

    {
        setUp(petLifecycle.injectOpen(
                        rampUsersPerSec(1).to(USERS_PER_SEC).during(RAMP_UP_SEC),
                        constantUsersPerSec(USERS_PER_SEC).during(DURATION_SEC)))
                .protocols(httpProtocol)
                .assertions(
                        global().failedRequests().percent().lt(MAX_FAILED_PERCENT),
                        global().responseTime().percentile(95.0).lt(MAX_P95_MS));
    }
}
