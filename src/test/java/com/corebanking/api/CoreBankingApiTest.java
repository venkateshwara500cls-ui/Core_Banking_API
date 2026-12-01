package com.corebanking.api;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)

public class CoreBankingApiTest {

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@BeforeEach
	void setUp() {
		RestAssured.baseURI = "http://localhost";
		RestAssured.port = port;
		RestAssured.basePath = "/api/accounts";
	}
	
	@Test
	@Order(1)
	@DisplayName("TC01 - Verify GET all accounts returns 200 OK within SLA and non-empty list")
	void testGetAllAccounts() {
		given()
        .accept(ContentType.JSON)               
    .when()
        .get()                                  
    .then()
        .log().ifValidationFails()              
        .statusCode(200)                         
        .contentType(ContentType.JSON)           
        .time(lessThan(2000L))                   
        .body("size()", greaterThan(0))           
        .body("accountNo", hasItem("1001000001"));
	}
	
	@Test
	@Order(2)
	@DisplayName("TC02 - Verify Balance endpoint matches JSON Schema and returns accurate fields")
	void testGetAccountBalanceAndSchema() {
        String testAccount = "1001000001";

        given()
            .pathParam("accNo", testAccount)         
        .when()
            .get("/balance/{accNo}")                  
        .then()
            .statusCode(200)
            .body(matchesJsonSchemaInClasspath("schemas/balance-schema.json")) 
            .body("accountNo", equalTo(testAccount))
            .body("fullName", notNullValue())
            .body("status", equalTo("ACTIVE"));
    }
	
	@Test
    @Order(3)
    @DisplayName("TC03 - Verify High-Value Accounts filter using Query Parameter")
    void testGetHighValueAccounts() {
        float minBalance = 50000.0f;

        given()
            .accept(ContentType.JSON)
            .queryParam("minBalance", minBalance)      
        .when()
            .get("/high-value")                        
        .then()
            .log().ifValidationFails()
            .statusCode(200)
            .contentType(ContentType.JSON)
            .body("size()", greaterThan(0))           
            .body("balance", everyItem(greaterThanOrEqualTo(minBalance))) 
            .body("$", everyItem(hasKey("ifscCode")))  
            .body("$", everyItem(hasKey("fullName"))); 
    }
	
	@Test
    @Order(4)
    @DisplayName("TC04 - Verify Highest Balance endpoint returns customer and branch name")
    void testGetHighestBalanceAccount() {
        given()
            .accept(ContentType.JSON)
        .when()
            .get("/highest-balance")
        .then()
            .log().ifValidationFails()
            .log().body()
            .statusCode(200)
            .contentType(ContentType.JSON)
            .body("fullName", notNullValue())
            .body("branchName", notNullValue())
            .body("balance", greaterThan(0.0f));
    }
	
	@Test
	@Order(5)
    @DisplayName("TC05 - Positive: Fetch Account Holders & Balances by City ")
	void testGetAccountsByCity() {
		String inputCity = "Pune";

     
        Response response = given()
            .accept(ContentType.JSON)
            .pathParam("cityName", inputCity)
        .when()
            .get("/city/{cityName}")
        .then()
            .log().ifValidationFails()
            .statusCode(200)
            .contentType(ContentType.JSON)
            .time(lessThan(2000L))
            .body("size()", greaterThan(0))
            .body("city", everyItem(equalToIgnoringCase(inputCity)))
            .body("fullName", everyItem(notNullValue()))
            .body("balance", everyItem(greaterThanOrEqualTo(0.0f)))
            .extract().response();

  
        List<String> holderNames = response.jsonPath().getList("fullName", String.class);
        List<Float> balances = response.jsonPath().getList("balance", Float.class);

 
        System.out.println("=== Accounts in " + inputCity + " ===");
        for (int i = 0; i < holderNames.size(); i++) {
            System.out.println((i + 1) + ". " + holderNames.get(i) + " | Balance: ₹" + balances.get(i));
        }
     
        Integer dbCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM accounts a INNER JOIN branches b ON a.branch_id = b.branch_id WHERE UPPER(b.city) = UPPER(?)",
                Integer.class, inputCity);

        assertEquals(dbCount, holderNames.size(), "API record count does not match MySQL DB count!");

	}
   
}