# Apache CXF Explicit SOAP Header Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/cxf-jaxws-soap-header-explicit/)._

This guide walks you through the process of adding an explicit SOAP header to a request with [Apache CXF](https://cxf.apache.org/) and [Spring Boot](https://spring.io/projects/spring-boot), and reading it in the endpoint. An explicit header is part of the message of the port type in the WSDL, so CXF puts it in the Java code without any extra option.

## What You Will Build

You will build the Ticket Agent web service of the [Apache CXF SOAP Header Example](../cxf-jaxws-soap-header/README.md) again: the client sends its client ID in a SOAP header, and the endpoint gives one client an extra flight. This time the WSDL defines the header explicitly. Tests call the service for two clients, and check the WSDL that the endpoint publishes.

## What You Need

* About 6 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25.
* Nothing else: the Maven wrapper downloads Maven for you, and the service runs on the Tomcat server that is embedded in Spring Boot.

This tutorial builds on the [Apache CXF SOAP Header Example](../cxf-jaxws-soap-header/README.md), which explains implicit headers, the client and the endpoint. Only the differences are explained here.

> [!TIP]
> If you want to learn more about Apache CXF, head over to the [Apache CXF tutorials page](../README.md).

## The WSDL

An explicit header is a part of the input message of the operation, next to the body. The binding then says which part goes in the SOAP header and which in the SOAP body. The `listFlightsRequest` message of `ticketagent.wsdl` has both parts:

```xml
  <wsdl:message name="listFlightsRequest">
    <wsdl:part name="header" element="xsTicketAgent:listFlightsRequestHeader" />
    <wsdl:part name="body" element="xsTicketAgent:listFlightsRequest" />
  </wsdl:message>

  <wsdl:message name="listFlightsResponse">
    <wsdl:part name="body" element="xsTicketAgent:listFlightsResponse" />
  </wsdl:message>

  <wsdl:portType name="TicketAgent">
    <wsdl:operation name="listFlights">
      <wsdl:input message="tns:listFlightsRequest" />
      <wsdl:output message="tns:listFlightsResponse" />
    </wsdl:operation>
  </wsdl:portType>

  <wsdl:binding name="TicketAgentSoap" type="tns:TicketAgent">
    <soap:binding style="document"
      transport="http://schemas.xmlsoap.org/soap/http" />
    <wsdl:operation name="listFlights">
      <wsdl:input>
        <soap:header message="tns:listFlightsRequest" part="header" use="literal" />
        <soap:body parts="body" use="literal" />
      </wsdl:input>
      <wsdl:output>
        <soap:body parts="body" use="literal" />
      </wsdl:output>
    </wsdl:operation>
  </wsdl:binding>
```

The types (`listFlightsRequestHeader` with a `clientId`, `listFlightsRequest`, `listFlightsResponse`) and the `wsdl:service` are the same as in the implicit header example. Compare with the implicit version:

| | Implicit header | Explicit header |
| --- | --- | --- |
| Header part | in a message of its own, which the port type doesn't use | in the input message of the operation, next to the body |
| `<soap:header message=...>` | `tns:listFlightsRequestHeader` | `tns:listFlightsRequest` |
| `<soap:body parts=...>` | `body` (the only part) | `body`, so that the header part isn't also put in the body |
| wsdl2java | needs `extendedSoapHeaders` | works as is |

## General Project Overview

Tools used:

* Apache CXF 4.2
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The project has the same structure as the implicit header example:

```text
cxf-jaxws-soap-header-explicit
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
    │   │       └── TicketAgentImpl.java
    │   └── resources
    │       ├── application.yml
    │       └── wsdl
    │           └── ticketagent.wsdl
    └── test/java/com/codenotfound
        └── SpringCxfApplicationTest.java
```

## Generate the Code

The `cxf-codegen-plugin` in the `pom.xml` has no `extendedSoapHeaders` option this time: the port type contains the header, so wsdl2java makes it a parameter anyway.

```xml
      <plugin>
        <groupId>org.apache.cxf</groupId>
        <artifactId>cxf-codegen-plugin</artifactId>
        <version>${cxf.version}</version>
        <executions>
          <execution>
            <goals>
              <goal>wsdl2java</goal>
            </goals>
            <configuration>
              <wsdlOptions>
                <wsdlOption>
                  <wsdl>${project.basedir}/src/main/resources/wsdl/ticketagent.wsdl</wsdl>
                  <wsdlLocation>classpath:wsdl/ticketagent.wsdl</wsdlLocation>
                </wsdlOption>
              </wsdlOptions>
            </configuration>
          </execution>
        </executions>
      </plugin>
```

After `./mvnw generate-sources`, the `listFlights()` method of the generated `TicketAgent` interface takes the parts in the order of the message, so the header comes first:

<!-- readme-check: skip -->
```java
public org.example.ticketagent.TFlightsResponse listFlights(
    @WebParam(partName = "header", name = "listFlightsRequestHeader", targetNamespace = "http://example.org/TicketAgent.xsd", header = true)
    org.example.ticketagent.TListFlightsHeader header,
    @WebParam(partName = "body", name = "listFlightsRequest", targetNamespace = "http://example.org/TicketAgent.xsd")
    org.example.ticketagent.TListFlights body
);
```

## The Endpoint and the Client

The code is the same as in the implicit header example, apart from the order of the parameters. The endpoint reads the client ID from the first parameter:

```java
  @Override
  public TFlightsResponse listFlights(TListFlightsHeader header, TListFlights body) {
    LOGGER.info("Endpoint received clientId='{}'", header.getClientId());

    TFlightsResponse response = new TFlightsResponse();
    response.getFlightNumber().add(BigInteger.valueOf(101));

    // our preferred client gets an extra flight
    if ("abc123".equals(header.getClientId())) {
      response.getFlightNumber().add(BigInteger.valueOf(202));
    }

    return response;
  }
```

And the client passes the header as the first argument:

```java
  public List<BigInteger> listFlights(String clientId) {
    TListFlights request = new TListFlights();
    request.setTravelDate(DatatypeFactory.newDefaultInstance().newXMLGregorianCalendar("2026-12-24"));
    request.setStartCity("LAX");
    request.setEndCity("SFO");

    // the SOAP header: a part of the request message, like the body
    TListFlightsHeader header = new TListFlightsHeader();
    header.setClientId(clientId);

    LOGGER.info("Client sending clientId='{}'", clientId);
    TFlightsResponse response = ticketAgentProxy.listFlights(header, request);

    LOGGER.info("Client received flightNumbers={}", response.getFlightNumber());
    return response.getFlightNumber();
  }
```

## Test the SOAP Header

The tests are the same too, except the one for the published WSDL: it checks that the header is a part of the request message, and that the binding sends that part in the SOAP header. The endpoint publishes our WSDL in the format of the WSDL4J library that CXF uses, which writes the `element` attribute before the `name` attribute.

```java
  @Test
  void testWsdlDefinesExplicitHeader() {
    String wsdl = RestClient.create().get().uri(address + "?wsdl").retrieve().body(String.class);

    // the header is a part of the request message of the port type, and the binding sends it
    // in the SOAP header
    assertThat(wsdl)
        .contains("<wsdl:part element=\"xsTicketAgent:listFlightsRequestHeader\" name=\"header\">")
        .contains("<soap:header message=\"tns:listFlightsRequest\" part=\"header\"");
  }
```

Run the tests with `./mvnw test`. The SOAP messages are exactly the same as in the implicit header example: explicit or implicit is a matter of how the WSDL describes the header, not of what goes over the wire. The output, shortened to the call of the preferred client and the payloads:

```text
2026-12-15T22:06:25.258+01:00  INFO 41968 --- [           main] c.codenotfound.client.TicketAgentClient  : Client sending clientId='abc123'
2026-12-15T22:06:25.262+01:00  INFO 41968 --- [nio-7586-exec-3] o.a.cxf.services.TicketAgent.REQ_IN      : REQ_IN
    Payload: <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/"><soap:Header><ns2:listFlightsRequestHeader xmlns:ns2="http://example.org/TicketAgent.xsd"><clientId>abc123</clientId></ns2:listFlightsRequestHeader></soap:Header><soap:Body><ns2:listFlightsRequest xmlns:ns2="http://example.org/TicketAgent.xsd"><travelDate>2026-12-24</travelDate><startCity>LAX</startCity><endCity>SFO</endCity></ns2:listFlightsRequest></soap:Body></soap:Envelope>

2026-12-15T22:06:25.263+01:00  INFO 41968 --- [nio-7586-exec-3] c.codenotfound.endpoint.TicketAgentImpl  : Endpoint received clientId='abc123'
2026-12-15T22:06:25.264+01:00  INFO 41968 --- [nio-7586-exec-3] o.a.cxf.services.TicketAgent.RESP_OUT    : RESP_OUT
    Payload: <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/"><soap:Body><ns2:listFlightsResponse xmlns:ns2="http://example.org/TicketAgent.xsd"><flightNumber>101</flightNumber><flightNumber>202</flightNumber></ns2:listFlightsResponse></soap:Body></soap:Envelope>

2026-12-15T22:06:25.265+01:00  INFO 41968 --- [           main] c.codenotfound.client.TicketAgentClient  : Client received flightNumbers=[101, 202]
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.701 s -- in com.codenotfound.SpringCxfApplicationTest
[INFO] BUILD SUCCESS
```

Because the messages are the same, the `curl` command of the implicit header example works against this service as well (`./mvnw spring-boot:run`).

## Which One to Use?

* An **explicit** header is part of the operation: every client sees it in the generated code and has to fill it in. That suits data that the operation needs, such as the client ID here.
* An **implicit** header keeps the operation clean. That suits data that is about the message rather than the business, such as a correlation ID. Infrastructure takes this further: WS-Security adds its headers with interceptors, without them being in the port type at all, as the [Apache CXF Digital Signature Example](../cxf-jaxws-digital-signature/README.md) shows.

## Summary

You defined a SOAP header explicitly, as a part of the input message, and saw that wsdl2java turns it into a method parameter without extra options, while the SOAP message stays the same as with an implicit header.

Next: log the SOAP messages that the client and the endpoint send and receive, in the [Apache CXF Logging Example](../cxf-jaxws-logging-logback/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/cxf-jaxws/issues).
