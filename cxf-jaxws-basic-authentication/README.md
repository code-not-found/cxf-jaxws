# Apache CXF Basic Authentication Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/cxf-jaxws-basic-authentication/)._

This guide walks you through the process of securing an [Apache CXF](https://cxf.apache.org/) web service with HTTP basic authentication, using [Spring Boot](https://spring.io/projects/spring-boot) and [Spring Security](https://spring.io/projects/spring-security), and of sending the username and password from a CXF client.

## What You Will Build

You will build a Spring Boot application with a Ticket Agent web service that only answers callers with a valid username and password, and a CXF client that sends them with every request. The tests call the service with the right password, with a wrong one, and without any.

## What You Need

* About 8 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25.
* Nothing else: the Maven wrapper downloads Maven for you, and Spring Boot starts an embedded Tomcat.

This tutorial builds on the [Apache CXF Spring Boot Example](../cxf-jaxws-spring-boot/README.md), which explains the `pom.xml`, the code generation from the WSDL, and the endpoint and client configuration. Only what is new is explained here.

> [!TIP]
> If you want to learn more about Apache CXF, head over to the [Apache CXF tutorials page](../README.md).

## What is Basic Authentication?

[Basic authentication](https://en.wikipedia.org/wiki/Basic_access_authentication) is a way for an HTTP client to send a username and password with a request. The client sends them in the `Authorization` header, which is built as follows:

1. Combine the username and password with a single colon: `codenotfound:p455w0rd`.
2. Encode the result with [Base64](https://datatracker.ietf.org/doc/html/rfc4648#section-4): `Y29kZW5vdGZvdW5kOnA0NTV3MHJk`.
3. Put the authentication scheme and a space in front of it: `Basic Y29kZW5vdGZvdW5kOnA0NTV3MHJk`.

> [!WARNING]
> Base64 is an encoding, not an encryption: anyone who sees the header can decode the password. Always combine basic authentication with HTTPS, as shown in the [Apache CXF HTTPS Example](../cxf-jaxws-https/README.md).

When a request has no valid credentials, the server answers with HTTP status `401 Unauthorized`, before the request reaches CXF:

```mermaid
flowchart TD
    A[TicketAgentClient] -->|request with Authorization header| B[Spring Security filter]
    B -->|valid username and password| C[CXFServlet]
    C --> D[TicketAgentImpl]
    B -->|missing or invalid| E[401 Unauthorized]
```

## General Project Overview

Tools used:

* Apache CXF 4.2
* Spring Security 7.2 (managed by Spring Boot)
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The web service is the Ticket Agent from the [W3C WSDL 1.1 specification](https://www.w3.org/TR/wsdl11elementidentifiers/#Iri-ref-ex), like in the [Apache CXF SOAP Header Example](../cxf-jaxws-soap-header/README.md), without the header: `src/main/resources/wsdl/ticketagent.wsdl`. To secure it, the `pom.xml` adds the Spring Boot security starter:

```xml
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-security</artifactId>
    </dependency>
```

The project has the following directory structure:

```text
cxf-jaxws-basic-authentication
├── .mvn/wrapper/maven-wrapper.properties
├── mvnw
├── mvnw.cmd
├── pom.xml
└── src
    ├── main
    │   ├── java/com/codenotfound
    │   │   ├── SpringCxfApplication.java
    │   │   ├── client
    │   │   │   ├── ClientConfig.java
    │   │   │   └── TicketAgentClient.java
    │   │   └── endpoint
    │   │       ├── EndpointConfig.java
    │   │       ├── TicketAgentImpl.java
    │   │       └── WebSecurityConfig.java
    │   └── resources
    │       ├── application.yml
    │       └── wsdl
    │           └── ticketagent.wsdl
    └── test
        └── java/com/codenotfound
            ├── SpringCxfApplicationTest.java
            └── SpringCxfApplicationWrongPasswordTest.java
```

## Secure the Endpoint

With Spring Security on the classpath, Spring Boot secures all HTTP endpoints of the application, including the `CXFServlet` and so our web service. It creates a single user, with the name and password from the `spring.security.user` properties in `src/main/resources/application.yml`:

```yaml
spring:
  security:
    # the only user that can call the web service
    user:
      name: codenotfound
      password: p455w0rd
```

> [!CAUTION]
> Don't put real passwords in the `application.yml`. Pass them in as an environment variable, like `SPRING_SECURITY_USER_PASSWORD`, or load them from a secret store.

The default security configuration of Spring Boot is meant for browsers. It protects every `POST` request against [cross-site request forgery](https://docs.spring.io/spring-security/reference/features/exploits/csrf.html) (CSRF), with a token that a web page receives from the server. A web service client has no such token, so Spring Security would reject every SOAP request, even with the right password.

So `WebSecurityConfig` replaces the defaults with its own `SecurityFilterChain`:

* Every request needs an authenticated user, who logs in with HTTP basic authentication. That includes the WSDL at `?wsdl`.
* No HTTP session is created: the client sends its credentials with every request.
* The CSRF protection does not apply to the web service path. The Spring Security documentation [recommends this](https://docs.spring.io/spring-security/reference/features/exploits/csrf.html#csrf-when) for services that are only used by non-browser clients. Code analyzers such as SonarQube flag it as a security issue, so the `// NOSONAR` comment marks it as reviewed.

```java
@Configuration
public class WebSecurityConfig {

  @Bean
  SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    return http
        // every request needs an authenticated user
        .authorizeHttpRequests(requests -> requests.anyRequest().authenticated())
        // the client authenticates with HTTP basic authentication
        .httpBasic(Customizer.withDefaults())
        // the client sends its credentials with every request: no HTTP session needed
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        // CSRF protection is for browsers: a web service client has no CSRF token. Only SOAP
        // clients call this path, never a browser, so ignoring CSRF is safe (Sonar java:S4502)
        .csrf(csrf -> csrf.ignoringRequestMatchers("/codenotfound/ws/**")) // NOSONAR
        .build();
  }
}
```

The endpoint doesn't need to know about the security. To show who called it, `TicketAgentImpl` logs the name of the authenticated user. CXF calls the endpoint on the thread of the HTTP request, so the `SecurityContext` in which Spring Security keeps that user is available:

```java
    // Spring Security keeps the authenticated user in the SecurityContext
    LOGGER.info("Endpoint called by user={}",
        SecurityContextHolder.getContext().getAuthentication().getName());
```

## Send the Credentials from the Client

The CXF client has to add the `Authorization` header to every request. The `JaxWsProxyFactoryBean` that creates the client proxy takes a username and a password: it turns them into an `AuthorizationPolicy` for the HTTP transport of the proxy, which adds the header to every request. `ClientConfig`:

```java
  @Bean
  public TicketAgent ticketAgentProxy(@Value("${app.ticketagent.address}") String address,
      @Value("${app.ticketagent.username}") String username,
      @Value("${app.ticketagent.password}") String password) {
    JaxWsProxyFactoryBean jaxWsProxyFactoryBean = new JaxWsProxyFactoryBean();
    jaxWsProxyFactoryBean.setServiceClass(TicketAgent.class);
    jaxWsProxyFactoryBean.setAddress(address);
    // the proxy sends these credentials with every request, with HTTP basic authentication
    jaxWsProxyFactoryBean.setUsername(username);
    jaxWsProxyFactoryBean.setPassword(password);

    return jaxWsProxyFactoryBean.create(TicketAgent.class);
  }
```

The proxy sends the header with the first request, without waiting for a `401` from the server: with the Tomcat access log turned on (`server.tomcat.accesslog.enabled`), each call of the client shows up as a single `POST` with status `200`.

> [!NOTE]
> The old version of this example looked up the `HTTPConduit` of the proxy and set an `AuthorizationPolicy` on it by hand. The `setUsername()` and `setPassword()` methods of [`ClientProxyFactoryBean`](https://javadoc.io/doc/org.apache.cxf/cxf-rt-frontend-simple/latest/org/apache/cxf/frontend/ClientProxyFactoryBean.html) do the same.

The credentials of the client are properties in the `application.yml`, next to the address of the service:

```yaml
app:
  ticketagent:
    # address of the Ticket Agent web service, used by the client
    address: http://localhost:${server.port}/codenotfound/ws/ticketagent
    # credentials that the client sends with every request
    username: codenotfound
    password: p455w0rd
```

## Test the Basic Authentication

`SpringCxfApplicationTest` starts the complete application on a free port, like in the [Spring Boot example](../cxf-jaxws-spring-boot/README.md). It checks that the client receives flight 101 and that the endpoint logged the user, and that a request for the WSDL without credentials gets a `401` with a `WWW-Authenticate: Basic` header.

`SpringCxfApplicationWrongPasswordTest` overrides the password of the client. The server answers with a `401`, which the proxy throws as a `WebServiceException`. Its cause is an `HTTPException` with the status code:

```java
// the client sends a different password than the one the server expects; CXF also logs the
// failed call, with its stack trace, as a warning: hide it to keep the test output readable
@SpringBootTest(webEnvironment = WebEnvironment.DEFINED_PORT,
    properties = {"app.ticketagent.password=wrong",
        "logging.level.org.apache.cxf.phase.PhaseInterceptorChain=ERROR"})
class SpringCxfApplicationWrongPasswordTest {

  private static final int PORT = TestSocketUtils.findAvailableTcpPort();

  @DynamicPropertySource
  static void serverPort(DynamicPropertyRegistry registry) {
    registry.add("server.port", () -> PORT);
  }

  @Autowired
  private TicketAgentClient ticketAgentClient;

  @Test
  void testListFlightsWithWrongPassword() {
    // the server answers with HTTP status 401, which the proxy throws as a WebServiceException
    assertThatThrownBy(() -> ticketAgentClient.listFlights())
        .isInstanceOf(WebServiceException.class).cause()
        .isInstanceOfSatisfying(HTTPException.class,
            e -> assertThat(e.getResponseCode()).isEqualTo(401));
  }
}
```

CXF also logs every failed call as a warning (`Interceptor for ... has thrown exception, unwinding now`), with the stack trace. The test raises the level of that logger to `ERROR`, to keep the test output readable.

Open a command prompt in the project root folder and run the tests (on Windows, use `mvnw` instead of `./mvnw`):

```bash
./mvnw verify
```

The result is a successful build, in which the endpoint logs the user that called it:

```text
2026-12-16T05:18:21.371+01:00  INFO 18520 --- [io-28042-exec-1] c.codenotfound.endpoint.TicketAgentImpl  : Endpoint called by user=codenotfound
2026-12-16T05:18:21.390+01:00  INFO 18520 --- [           main] c.codenotfound.client.TicketAgentClient  : Client received flights=[101]
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 3.170 s -- in com.codenotfound.SpringCxfApplicationTest
[INFO] Running com.codenotfound.SpringCxfApplicationWrongPasswordTest
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.381 s -- in com.codenotfound.SpringCxfApplicationWrongPasswordTest
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

## Try It Out

Start the application with `./mvnw spring-boot:run`, and send a request without credentials with `curl`:

```bash
curl -i -H "Content-Type: text/xml" -d '<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:tic="http://example.org/TicketAgent.xsd"><soapenv:Body><tic:listFlightsRequest><travelDate>2026-12-24</travelDate><startCity>LAX</startCity><endCity>SFO</endCity></tic:listFlightsRequest></soapenv:Body></soapenv:Envelope>' http://localhost:8080/codenotfound/ws/ticketagent
```

Spring Security answers with a `401`, and the `WWW-Authenticate` header tells the client to use basic authentication:

```text
HTTP/1.1 401
WWW-Authenticate: Basic realm="Realm", charset="UTF-8"
```

Add the credentials with `-u codenotfound:p455w0rd`, and the endpoint answers with flight 101:

```text
<soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/"><soap:Body><ns2:listFlightsResponse xmlns:ns2="http://example.org/TicketAgent.xsd"><flightNumber>101</flightNumber></ns2:listFlightsResponse></soap:Body></soap:Envelope>
```

## Summary

You secured a CXF web service with HTTP basic authentication: Spring Security checks the username and password of every request before it reaches CXF, and the CXF client proxy sends them in the `Authorization` header of every request.

Next: encrypt the connection between client and server, so nobody can read the password on the way, in the [Apache CXF HTTPS Example](../cxf-jaxws-https/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/cxf-jaxws/issues).
