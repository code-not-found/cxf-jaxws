# Apache CXF SOAP Header Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/cxf-jaxws-soap-header/)._

This guide walks you through the process of adding a SOAP header to a request with [Apache CXF](https://cxf.apache.org/) and [Spring Boot](https://spring.io/projects/spring-boot), and reading it in the endpoint. The header is an implicit header: the WSDL defines it in the binding only, so CXF needs an extra option to make it part of the Java code.

## What You Will Build

You will build a Ticket Agent web service that lists flights. The client sends its client ID in a SOAP header, and the endpoint gives one client an extra flight. Tests call the service for two clients, and check the WSDL that the endpoint publishes.

## What You Need

* About 9 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25.
* Nothing else: the Maven wrapper downloads Maven for you, and the service runs on the Tomcat server that is embedded in Spring Boot.

This tutorial builds on the [Apache CXF Spring Boot Example](../cxf-jaxws-spring-boot/README.md), which explains the Maven setup, the endpoint and the client configuration.

> [!TIP]
> If you want to learn more about Apache CXF, head over to the [Apache CXF tutorials page](../README.md).

## Implicit and Explicit Headers

A SOAP message has an optional `Header` next to its `Body`. Headers carry information that is not part of the business data, such as a client ID, a transaction ID or security tokens. A WSDL can define a header in two ways:

* An **explicit** header is a part of the message of the port type, just like the body. The operation itself takes the header data.
* An **implicit** header is only in the binding (a `<soap:header>` element) and refers to a message that the port type doesn't use. The operation is the same with or without the header: it's a detail of how the operation is sent over SOAP.

This example uses an implicit header. Explicit headers are the subject of the [Apache CXF Explicit SOAP Header Example](../cxf-jaxws-soap-header-explicit/README.md).

```mermaid
flowchart TD
    A[TicketAgentClient] -->|TListFlights + TListFlightsHeader| B[JAX-WS proxy]
    B -->|"SOAP request: clientId in the Header"| C[CXFServlet]
    C -->|TListFlights + TListFlightsHeader| D[TicketAgentImpl]
    D -->|TFlightsResponse| C
    C -->|SOAP response| B
    B -->|flight numbers| A
```

## The WSDL

The `ticketagent.wsdl` is based on the TicketAgent example of the [W3C WSDL 1.1 specification](https://www.w3.org/TR/wsdl11elementidentifiers/#Iri-ref-ex). The `listFlights` operation takes a travel date, a start city and an end city, and returns flight numbers. We added a `listFlightsRequestHeader` element with a `clientId`, and a `wsdl:service` with the address of the endpoint:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<wsdl:definitions targetNamespace="http://example.org/TicketAgent.wsdl11"
  xmlns:tns="http://example.org/TicketAgent.wsdl11" xmlns:wsdl="http://schemas.xmlsoap.org/wsdl/"
  xmlns:xs="http://www.w3.org/2001/XMLSchema" xmlns:xsTicketAgent="http://example.org/TicketAgent.xsd"
  xmlns:soap="http://schemas.xmlsoap.org/wsdl/soap/">

  <wsdl:types>
    <xs:schema xmlns:xsTicketAgent="http://example.org/TicketAgent.xsd"
      targetNamespace="http://example.org/TicketAgent.xsd">

      <xs:element name="listFlightsRequest" type="xsTicketAgent:tListFlights" />
      <xs:complexType name="tListFlights">
        <xs:sequence>
          <xs:element name="travelDate" type="xs:date" />
          <xs:element name="startCity" type="xs:string" />
          <xs:element name="endCity" type="xs:string" />
        </xs:sequence>
      </xs:complexType>

      <xs:element name="listFlightsResponse" type="xsTicketAgent:tFlightsResponse" />
      <xs:complexType name="tFlightsResponse">
        <xs:sequence>
          <xs:element name="flightNumber" type="xs:integer"
            minOccurs="0" maxOccurs="unbounded" />
        </xs:sequence>
      </xs:complexType>

      <xs:element name="listFlightsRequestHeader" type="xsTicketAgent:tListFlightsHeader" />
      <xs:complexType name="tListFlightsHeader">
        <xs:sequence>
          <xs:element name="clientId" type="xs:string" />
        </xs:sequence>
      </xs:complexType>
    </xs:schema>
  </wsdl:types>

  <wsdl:message name="listFlightsRequest">
    <wsdl:part name="body" element="xsTicketAgent:listFlightsRequest" />
  </wsdl:message>

  <wsdl:message name="listFlightsResponse">
    <wsdl:part name="body" element="xsTicketAgent:listFlightsResponse" />
  </wsdl:message>

  <wsdl:message name="listFlightsRequestHeader">
    <wsdl:part name="header" element="xsTicketAgent:listFlightsRequestHeader" />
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
        <soap:header message="tns:listFlightsRequestHeader" part="header" use="literal" />
        <soap:body parts="body" use="literal" />
      </wsdl:input>
      <wsdl:output>
        <soap:body parts="body" use="literal" />
      </wsdl:output>
    </wsdl:operation>
  </wsdl:binding>

  <wsdl:service name="TicketAgentService">
    <wsdl:port name="TicketAgentPort" binding="tns:TicketAgentSoap">
      <soap:address location="http://localhost:8080/codenotfound/ws/ticketagent" />
    </wsdl:port>
  </wsdl:service>

</wsdl:definitions>
```

The input of the `listFlights` operation in the port type is the `listFlightsRequest` message only. The `listFlightsRequestHeader` message appears in the `<soap:header>` of the binding, which makes it an implicit header.

## General Project Overview

Tools used:

* Apache CXF 4.2
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The project has the following directory structure:

```text
cxf-jaxws-soap-header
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

## Generate the Header Parameter

By default, [wsdl2java](https://cxf.apache.org/docs/wsdl-to-java.html) only looks at the port type when it creates the methods of the service interface. It generates the `TListFlightsHeader` class for the header element, but the `listFlights()` method only takes the body:

<!-- readme-check: skip -->
```java
public org.example.ticketagent.TFlightsResponse listFlights(
    @WebParam(partName = "body", name = "listFlightsRequest", targetNamespace = "http://example.org/TicketAgent.xsd")
    org.example.ticketagent.TListFlights body
);
```

The `extendedSoapHeaders` option (`-exsh` on the command line) makes it also process the headers of the binding. Add it to the `wsdlOption` of the `cxf-codegen-plugin` in the `pom.xml`:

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
                  <!-- also map the implicit SOAP headers to method parameters (wsdl2java -exsh) -->
                  <extendedSoapHeaders>true</extendedSoapHeaders>
                </wsdlOption>
              </wsdlOptions>
            </configuration>
          </execution>
        </executions>
      </plugin>
```

Run `./mvnw generate-sources` and the method in `target/generated-sources/cxf/org/example/ticketagent_wsdl11/TicketAgent.java` gets a second parameter for the header. The `header = true` of its `@WebParam` tells JAX-WS to put it in the SOAP header instead of the body:

<!-- readme-check: skip -->
```java
public org.example.ticketagent.TFlightsResponse listFlights(
    @WebParam(partName = "body", name = "listFlightsRequest", targetNamespace = "http://example.org/TicketAgent.xsd")
    org.example.ticketagent.TListFlights body,
    @WebParam(partName = "header", name = "listFlightsRequestHeader", targetNamespace = "http://example.org/TicketAgent.xsd", header = true)
    org.example.ticketagent.TListFlightsHeader header
);
```

The `pom.xml` has one more dependency than in the Spring Boot example: `cxf-rt-features-logging`, which contains the `LoggingFeature` that we use to show the SOAP messages with their header.

```xml
    <dependency>
      <groupId>org.apache.cxf</groupId>
      <artifactId>cxf-rt-features-logging</artifactId>
      <version>${cxf.version}</version>
    </dependency>
```

## Read the Header in the Endpoint

`TicketAgentImpl` implements the generated interface, so it gets the header as the second parameter of `listFlights()`. Client `abc123` gets an extra flight.

```java
package com.codenotfound.endpoint;

import java.math.BigInteger;

import jakarta.jws.WebService;

import org.apache.cxf.feature.Features;
import org.example.ticketagent.TFlightsResponse;
import org.example.ticketagent.TListFlights;
import org.example.ticketagent.TListFlightsHeader;
import org.example.ticketagent_wsdl11.TicketAgent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@WebService(endpointInterface = "org.example.ticketagent_wsdl11.TicketAgent",
    targetNamespace = "http://example.org/TicketAgent.wsdl11",
    serviceName = "TicketAgentService", portName = "TicketAgentPort",
    wsdlLocation = "classpath:wsdl/ticketagent.wsdl")
// logs the SOAP messages that the endpoint receives and sends
@Features(features = "org.apache.cxf.ext.logging.LoggingFeature")
public class TicketAgentImpl implements TicketAgent {

  private static final Logger LOGGER = LoggerFactory.getLogger(TicketAgentImpl.class);

  @Override
  public TFlightsResponse listFlights(TListFlights body, TListFlightsHeader header) {
    LOGGER.info("Endpoint received clientId='{}'", header.getClientId());

    TFlightsResponse response = new TFlightsResponse();
    response.getFlightNumber().add(BigInteger.valueOf(101));

    // our preferred client gets an extra flight
    if ("abc123".equals(header.getClientId())) {
      response.getFlightNumber().add(BigInteger.valueOf(202));
    }

    return response;
  }
}
```

* The `@WebService` annotation makes CXF publish our WSDL, with the implicit header, instead of a WSDL generated from the Java code. The `serviceName` and `portName` refer to the `wsdl:service` we added to the WSDL.
* The CXF [`@Features`](https://cxf.apache.org/docs/annotations.html) annotation adds the [`LoggingFeature`](https://cxf.apache.org/docs/message-logging.html) to the endpoint. It logs the SOAP messages at `INFO` level, through the `org.apache.cxf.services` loggers that `application.yml` turns on. The [Apache CXF Logging Example](../cxf-jaxws-logging-logback/README.md) explains the logging in detail.

`EndpointConfig` publishes the endpoint at `/ticketagent`, as in the Spring Boot example:

```java
package com.codenotfound.endpoint;

import org.apache.cxf.Bus;
import org.apache.cxf.jaxws.EndpointImpl;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class EndpointConfig {

  @Bean
  public EndpointImpl ticketAgentEndpoint(Bus bus) {
    EndpointImpl endpoint = new EndpointImpl(bus, new TicketAgentImpl());
    endpoint.publish("/ticketagent");

    return endpoint;
  }
}
```

```yaml
server:
  port: 8080

cxf:
  # base path of the CXF servlet: all web services are available under this path
  path: /codenotfound/ws

app:
  ticketagent:
    # address of the Ticket Agent web service, used by the client
    address: http://localhost:${server.port}/codenotfound/ws/ticketagent

logging:
  level:
    root: WARN
    com.codenotfound: INFO
    # the SOAP messages logged by the CXF LoggingFeature
    org.apache.cxf.services: INFO
```

## Add the Header in the Client

`ClientConfig` creates the JAX-WS proxy for the `TicketAgent` interface:

```java
package com.codenotfound.client;

import org.apache.cxf.jaxws.JaxWsProxyFactoryBean;
import org.example.ticketagent_wsdl11.TicketAgent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClientConfig {

  @Bean
  public TicketAgent ticketAgentProxy(@Value("${app.ticketagent.address}") String address) {
    JaxWsProxyFactoryBean jaxWsProxyFactoryBean = new JaxWsProxyFactoryBean();
    jaxWsProxyFactoryBean.setServiceClass(TicketAgent.class);
    jaxWsProxyFactoryBean.setAddress(address);

    return jaxWsProxyFactoryBean.create(TicketAgent.class);
  }
}
```

Because the proxy implements the same interface, the client adds the header by passing a `TListFlightsHeader` as the second argument. There is no need to touch the SOAP message itself:

```java
package com.codenotfound.client;

import java.math.BigInteger;
import java.util.List;

import javax.xml.datatype.DatatypeFactory;

import org.example.ticketagent.TFlightsResponse;
import org.example.ticketagent.TListFlights;
import org.example.ticketagent.TListFlightsHeader;
import org.example.ticketagent_wsdl11.TicketAgent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class TicketAgentClient {

  private static final Logger LOGGER = LoggerFactory.getLogger(TicketAgentClient.class);

  private final TicketAgent ticketAgentProxy;

  public TicketAgentClient(TicketAgent ticketAgentProxy) {
    this.ticketAgentProxy = ticketAgentProxy;
  }

  public List<BigInteger> listFlights(String clientId) {
    TListFlights request = new TListFlights();
    request.setTravelDate(DatatypeFactory.newDefaultInstance().newXMLGregorianCalendar("2026-12-24"));
    request.setStartCity("LAX");
    request.setEndCity("SFO");

    // the SOAP header: a second parameter of the generated method
    TListFlightsHeader header = new TListFlightsHeader();
    header.setClientId(clientId);

    LOGGER.info("Client sending clientId='{}'", clientId);
    TFlightsResponse response = ticketAgentProxy.listFlights(request, header);

    LOGGER.info("Client received flightNumbers={}", response.getFlightNumber());
    return response.getFlightNumber();
  }
}
```

JAXB maps the `xs:date` of the travel date to an `XMLGregorianCalendar`, which the `DatatypeFactory` creates from a date in ISO format.

## Test the SOAP Header

`SpringCxfApplicationTest` starts the application on a free port, as in the Spring Boot example, and calls the service for the preferred client and for another one. The third test checks that the published WSDL still has the implicit header in the binding.

```java
package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigInteger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.TestSocketUtils;
import org.springframework.web.client.RestClient;

import com.codenotfound.client.TicketAgentClient;

@SpringBootTest(webEnvironment = WebEnvironment.DEFINED_PORT)
class SpringCxfApplicationTest {

  // a free port instead of 8080, so the test also runs when something else uses port 8080
  private static final int PORT = TestSocketUtils.findAvailableTcpPort();

  @DynamicPropertySource
  static void serverPort(DynamicPropertyRegistry registry) {
    registry.add("server.port", () -> PORT);
  }

  @Autowired
  private TicketAgentClient ticketAgentClient;

  @Value("${app.ticketagent.address}")
  private String address;

  @Test
  void testListFlightsForPreferredClient() {
    assertThat(ticketAgentClient.listFlights("abc123"))
        .containsExactly(BigInteger.valueOf(101), BigInteger.valueOf(202));
  }

  @Test
  void testListFlightsForOtherClient() {
    assertThat(ticketAgentClient.listFlights("xyz789")).containsExactly(BigInteger.valueOf(101));
  }

  @Test
  void testWsdlDefinesImplicitHeader() {
    String wsdl = RestClient.create().get().uri(address + "?wsdl").retrieve().body(String.class);

    // the header is only in the binding, not in the message of the port type
    assertThat(wsdl).contains("<soap:header message=\"tns:listFlightsRequestHeader\" part=\"header\"");
  }
}
```

Run the tests with `./mvnw test`. The `LoggingFeature` shows the `clientId` in the `soap:Header` of the request that the endpoint receives (`REQ_IN`), and the response with the extra flight (`RESP_OUT`). Shortened to the call of the preferred client:

```text
2026-12-15T22:03:00.862+01:00  INFO 52004 --- [           main] c.codenotfound.client.TicketAgentClient  : Client sending clientId='abc123'
2026-12-15T22:03:00.866+01:00  INFO 52004 --- [io-35867-exec-2] o.a.cxf.services.TicketAgent.REQ_IN      : REQ_IN
    Address: http://localhost:35867/codenotfound/ws/ticketagent
    HttpMethod: POST
    Content-Type: text/xml; charset=UTF-8
    ExchangeId: 0be2a0e0-102b-4f11-b712-fb0b01e2cfd4
    ServiceName: TicketAgentService
    PortName: TicketAgentPort
    PortTypeName: TicketAgent
    Headers: {SOAPAction="", Accept=*/*, User-Agent=Apache-CXF/4.2.5, connection=Upgrade, HTTP2-Settings, content-type=text/xml; charset=UTF-8, Host=localhost:35867, HTTP2-Settings=AAEAAEAAAAIAAAAAAAMAAAAAAAQBAAAAAAUAAEAAAAYABgAA, Content-Length=450, Upgrade=h2c}
    Payload: <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/"><soap:Header><ns2:listFlightsRequestHeader xmlns:ns2="http://example.org/TicketAgent.xsd"><clientId>abc123</clientId></ns2:listFlightsRequestHeader></soap:Header><soap:Body><ns2:listFlightsRequest xmlns:ns2="http://example.org/TicketAgent.xsd"><travelDate>2026-12-24</travelDate><startCity>LAX</startCity><endCity>SFO</endCity></ns2:listFlightsRequest></soap:Body></soap:Envelope>

2026-12-15T22:03:00.867+01:00  INFO 52004 --- [io-35867-exec-2] c.codenotfound.endpoint.TicketAgentImpl  : Endpoint received clientId='abc123'
2026-12-15T22:03:00.868+01:00  INFO 52004 --- [io-35867-exec-2] o.a.cxf.services.TicketAgent.RESP_OUT    : RESP_OUT
    Address: http://localhost:35867/codenotfound/ws/ticketagent
    Content-Type: text/xml
    ResponseCode: 200
    ExchangeId: 0be2a0e0-102b-4f11-b712-fb0b01e2cfd4
    ServiceName: TicketAgentService
    PortName: TicketAgentPort
    PortTypeName: TicketAgent
    Headers: {Content-Type=text/xml;charset=UTF-8}
    Payload: <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/"><soap:Body><ns2:listFlightsResponse xmlns:ns2="http://example.org/TicketAgent.xsd"><flightNumber>101</flightNumber><flightNumber>202</flightNumber></ns2:listFlightsResponse></soap:Body></soap:Envelope>

2026-12-15T22:03:00.869+01:00  INFO 52004 --- [           main] c.codenotfound.client.TicketAgentClient  : Client received flightNumbers=[101, 202]
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.770 s -- in com.codenotfound.SpringCxfApplicationTest
[INFO] BUILD SUCCESS
```

> [!NOTE]
> The `Upgrade=h2c` and `HTTP2-Settings` HTTP headers don't come from our code. Since CXF 4, the client sends its requests with the HTTP client of the JDK, which offers the server an upgrade to HTTP/2 without TLS (`h2c`). Tomcat doesn't have HTTP/2 turned on here, so it ignores the offer and the call stays on HTTP/1.1.

## Run the Web Service

Start the application with `./mvnw spring-boot:run` and call the service with `curl`. The header goes in the `soapenv:Header` element:

```bash
curl -H "Content-Type: text/xml" -d '<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:tic="http://example.org/TicketAgent.xsd"><soapenv:Header><tic:listFlightsRequestHeader><clientId>abc123</clientId></tic:listFlightsRequestHeader></soapenv:Header><soapenv:Body><tic:listFlightsRequest><travelDate>2026-12-24</travelDate><startCity>LAX</startCity><endCity>SFO</endCity></tic:listFlightsRequest></soapenv:Body></soapenv:Envelope>' http://localhost:8080/codenotfound/ws/ticketagent
```

```text
<soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/"><soap:Body><ns2:listFlightsResponse xmlns:ns2="http://example.org/TicketAgent.xsd"><flightNumber>101</flightNumber><flightNumber>202</flightNumber></ns2:listFlightsResponse></soap:Body></soap:Envelope>
```

## Summary

You added an implicit SOAP header to a WSDL, had wsdl2java turn it into a method parameter with `extendedSoapHeaders`, and used it in the client and the endpoint like any other parameter.

Next: define the header in the port type instead, in the [Apache CXF Explicit SOAP Header Example](../cxf-jaxws-soap-header-explicit/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/cxf-jaxws/issues).
