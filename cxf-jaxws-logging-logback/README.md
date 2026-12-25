# Apache CXF Logging Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/cxf-jaxws-logging-logback/)._

This guide walks you through the process of logging the SOAP request, response and fault messages of an [Apache CXF](https://cxf.apache.org/) client and endpoint in [Spring Boot](https://spring.io/projects/spring-boot), with the logging interceptors and the logging feature of CXF.

## What You Will Build

You will build a Ticket Agent web service that lists flights, or answers with a SOAP fault for an unknown city. The client logs the messages with logging interceptors, the endpoint with the logging feature. Tests call the service and check in the captured output that every message was logged.

## What You Need

* About 9 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25.
* Nothing else: the Maven wrapper downloads Maven for you, and the service runs on the Tomcat server that is embedded in Spring Boot.

This tutorial builds on the [Apache CXF Spring Boot Example](../cxf-jaxws-spring-boot/README.md), which explains the Maven setup, the endpoint and the client configuration.

> [!TIP]
> If you want to learn more about Apache CXF, head over to the [Apache CXF tutorials page](../README.md).

## Interceptors and Features

[Interceptors](https://cxf.apache.org/docs/interceptors.html) are the building blocks of CXF. Every message, incoming or outgoing, passes through a chain of interceptors. Each interceptor does one job, such as reading the XML or calling the service implementation, and it runs in a phase of the chain. There are four chains, for each client and for each endpoint:

| Chain | On the client | On the endpoint |
| --- | --- | --- |
| out | the request | the response |
| in | the response | the request |
| out fault | (not used in this example) | the SOAP fault |
| in fault | the SOAP fault | (not used in this example) |

A [feature](https://cxf.apache.org/docs/featureslist.html) bundles related interceptors: it adds them to the right chains in one go. You can add interceptors and features to a client, an endpoint or the CXF bus (and so to every client and endpoint on it).

The [`cxf-rt-features-logging`](https://cxf.apache.org/docs/message-logging.html) module has both: a `LoggingInInterceptor` for incoming messages, a `LoggingOutInterceptor` for outgoing messages, and a `LoggingFeature` that adds them to all four chains. This example uses the interceptors on the client and the feature on the endpoint, to show both.

```mermaid
flowchart TD
    A[TicketAgentClient] --> B[JAX-WS proxy<br/>LoggingOutInterceptor: REQ_OUT<br/>LoggingInInterceptor: RESP_IN, FAULT_IN]
    B -->|SOAP request| C[TicketAgent endpoint<br/>LoggingFeature: REQ_IN, RESP_OUT, FAULT_OUT]
    C -->|SOAP response or fault| B
```

## The WSDL

The `ticketagent.wsdl` is the TicketAgent example of the [W3C WSDL 1.1 specification](https://www.w3.org/TR/wsdl11elementidentifiers/#Iri-ref-ex), with a `wsdl:service` and a fault: a `listFlightsFault` with an error message, which the `listFlights` operation can return.

```xml
      <xs:element name="listFlightsFault" type="xsTicketAgent:tFlightsFault" />
      <xs:complexType name="tFlightsFault">
        <xs:sequence>
          <xs:element name="errorMessage" type="xs:string" />
        </xs:sequence>
      </xs:complexType>
```

```xml
  <wsdl:message name="listFlightsFault">
    <wsdl:part name="body" element="xsTicketAgent:listFlightsFault" />
  </wsdl:message>

  <wsdl:portType name="TicketAgent">
    <wsdl:operation name="listFlights">
      <wsdl:input message="tns:listFlightsRequest" />
      <wsdl:output message="tns:listFlightsResponse" />
      <wsdl:fault name="listFlightsFault" message="tns:listFlightsFault" />
    </wsdl:operation>
  </wsdl:portType>

  <wsdl:binding name="TicketAgentSoap" type="tns:TicketAgent">
    <soap:binding style="document"
      transport="http://schemas.xmlsoap.org/soap/http" />
    <wsdl:operation name="listFlights">
      <wsdl:input>
        <soap:body parts="body" use="literal" />
      </wsdl:input>
      <wsdl:output>
        <soap:body parts="body" use="literal" />
      </wsdl:output>
      <wsdl:fault name="listFlightsFault">
        <soap:fault name="listFlightsFault" use="literal" />
      </wsdl:fault>
    </wsdl:operation>
  </wsdl:binding>
```

For the fault, wsdl2java generates a `ListFlightsFault` exception, which the `listFlights()` method of the `TicketAgent` interface declares. Its `getFaultInfo()` returns the `TFlightsFault` with the error message.

## General Project Overview

Tools used:

* Apache CXF 4.2
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The project has the following directory structure:

```text
cxf-jaxws-logging-logback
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

The `pom.xml` is the one of the Spring Boot example, with the TicketAgent WSDL and one more dependency, for the logging interceptors and feature:

```xml
    <dependency>
      <groupId>org.apache.cxf</groupId>
      <artifactId>cxf-rt-features-logging</artifactId>
      <version>${cxf.version}</version>
    </dependency>
```

## Log the Endpoint Messages with the Logging Feature

`TicketAgentImpl` returns a flight, or throws the generated `ListFlightsFault` for the unknown city `XYZ`. CXF turns the exception into a SOAP fault, with the `TFlightsFault` in its `detail`.

```java
package com.codenotfound.endpoint;

import java.math.BigInteger;

import jakarta.jws.WebService;

import org.example.ticketagent.TFlightsFault;
import org.example.ticketagent.TFlightsResponse;
import org.example.ticketagent.TListFlights;
import org.example.ticketagent_wsdl11.ListFlightsFault;
import org.example.ticketagent_wsdl11.TicketAgent;

@WebService(endpointInterface = "org.example.ticketagent_wsdl11.TicketAgent",
    targetNamespace = "http://example.org/TicketAgent.wsdl11",
    serviceName = "TicketAgentService", portName = "TicketAgentPort",
    wsdlLocation = "classpath:wsdl/ticketagent.wsdl")
public class TicketAgentImpl implements TicketAgent {

  @Override
  public TFlightsResponse listFlights(TListFlights body) throws ListFlightsFault {
    if ("XYZ".equals(body.getStartCity())) {
      TFlightsFault fault = new TFlightsFault();
      fault.setErrorMessage("no city named XYZ");

      throw new ListFlightsFault("unknown city", fault);
    }

    TFlightsResponse response = new TFlightsResponse();
    response.getFlightNumber().add(BigInteger.valueOf(101));

    return response;
  }
}
```

`EndpointConfig` adds a `LoggingFeature` to the endpoint before it publishes it. `setPrettyLogging(true)` indents the XML, which makes larger messages easier to read (and the log longer).

```java
package com.codenotfound.endpoint;

import org.apache.cxf.Bus;
import org.apache.cxf.ext.logging.LoggingFeature;
import org.apache.cxf.jaxws.EndpointImpl;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class EndpointConfig {

  @Bean
  public EndpointImpl ticketAgentEndpoint(Bus bus) {
    EndpointImpl endpoint = new EndpointImpl(bus, new TicketAgentImpl());
    // logs the requests that the endpoint receives, and the responses and faults that it sends
    endpoint.getFeatures().add(loggingFeature());
    endpoint.publish("/ticketagent");

    return endpoint;
  }

  private static LoggingFeature loggingFeature() {
    LoggingFeature loggingFeature = new LoggingFeature();
    // indents the XML of the SOAP messages
    loggingFeature.setPrettyLogging(true);

    return loggingFeature;
  }
}
```

The feature has more options, for example `setLimit()` for the maximum size of a logged message (48 KB by default) and `setSensitiveElementNames()` to mask elements such as passwords. Instead of in Java, you can also add the feature with the CXF `@Features` annotation on the implementation class, as the [Apache CXF SOAP Header Example](../cxf-jaxws-soap-header/README.md) does.

## Log the Client Messages with the Logging Interceptors

`ClientConfig` adds the interceptors one by one to the chains of the client:

```java
package com.codenotfound.client;

import org.apache.cxf.ext.logging.LoggingInInterceptor;
import org.apache.cxf.ext.logging.LoggingOutInterceptor;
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

    // logs the requests that the client sends
    jaxWsProxyFactoryBean.getOutInterceptors().add(new LoggingOutInterceptor());
    // logs the responses that the client receives
    jaxWsProxyFactoryBean.getInInterceptors().add(new LoggingInInterceptor());
    // logs the faults that the client receives: they go through a chain of their own
    jaxWsProxyFactoryBean.getInFaultInterceptors().add(new LoggingInInterceptor());

    return jaxWsProxyFactoryBean.create(TicketAgent.class);
  }
}
```

> [!IMPORTANT]
> A SOAP fault doesn't pass the in chain but the in fault chain. Without the `LoggingInInterceptor` in `getInFaultInterceptors()`, the client logs its requests and normal responses, but not the faults it receives. The feature on the endpoint doesn't have this problem: it adds the interceptors to all chains.

`TicketAgentClient` sends a request with the start and end city, and returns the flight numbers. A SOAP fault comes back as the `ListFlightsFault` exception.

```java
package com.codenotfound.client;

import java.math.BigInteger;
import java.util.List;

import javax.xml.datatype.DatatypeFactory;

import org.example.ticketagent.TListFlights;
import org.example.ticketagent_wsdl11.ListFlightsFault;
import org.example.ticketagent_wsdl11.TicketAgent;
import org.springframework.stereotype.Component;

@Component
public class TicketAgentClient {

  private final TicketAgent ticketAgentProxy;

  public TicketAgentClient(TicketAgent ticketAgentProxy) {
    this.ticketAgentProxy = ticketAgentProxy;
  }

  public List<BigInteger> listFlights(String startCity, String endCity) throws ListFlightsFault {
    TListFlights request = new TListFlights();
    request.setTravelDate(DatatypeFactory.newDefaultInstance().newXMLGregorianCalendar("2026-12-24"));
    request.setStartCity(startCity);
    request.setEndCity(endCity);

    return ticketAgentProxy.listFlights(request).getFlightNumber();
  }
}
```

## Configure the Log Levels

The logging interceptors log through SLF4J, which Spring Boot connects to Logback. They log at `INFO` level, to a logger named `org.apache.cxf.services.<port type>.<type>`. The type tells which message it is:

| Logger | Message | Logged by (here) |
| --- | --- | --- |
| `org.apache.cxf.services.TicketAgent.REQ_OUT` | request sent | client |
| `org.apache.cxf.services.TicketAgent.REQ_IN` | request received | endpoint |
| `org.apache.cxf.services.TicketAgent.RESP_OUT` | response sent | endpoint |
| `org.apache.cxf.services.TicketAgent.RESP_IN` | response received | client |
| `org.apache.cxf.services.TicketAgent.FAULT_OUT` | fault sent | endpoint |
| `org.apache.cxf.services.TicketAgent.FAULT_IN` | fault received | client |

With Spring Boot, you set the levels in `application.yml`. The root level is `WARN`, so `org.apache.cxf.services` must be set to `INFO` to see the messages:

```yaml
logging:
  level:
    root: WARN
    com.codenotfound: INFO
    # the CXF logging interceptors log the SOAP messages at INFO level
    org.apache.cxf.services: INFO
```

As both the client and the endpoint log, every message shows up twice in this example. In an application that only is a client or an endpoint, that doesn't happen. To fine-tune it anyway, set single loggers to a higher level. For example, to only see the messages that are sent:

<!-- readme-check: skip -->
```yaml
logging:
  level:
    org.apache.cxf.services: INFO
    org.apache.cxf.services.TicketAgent.REQ_IN: WARN
    org.apache.cxf.services.TicketAgent.RESP_IN: WARN
    org.apache.cxf.services.TicketAgent.FAULT_IN: WARN
```

## Test the Logging

`SpringCxfApplicationTest` calls the service once for a known and once for the unknown city. Spring Boot's `OutputCaptureExtension` captures what the application writes to the console, so the tests can check that every message was logged.

```java
package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigInteger;

import org.example.ticketagent_wsdl11.ListFlightsFault;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.TestSocketUtils;

import com.codenotfound.client.TicketAgentClient;

@SpringBootTest(webEnvironment = WebEnvironment.DEFINED_PORT)
@ExtendWith(OutputCaptureExtension.class)
class SpringCxfApplicationTest {

  // a free port instead of 8080, so the test also runs when something else uses port 8080
  private static final int PORT = TestSocketUtils.findAvailableTcpPort();

  @DynamicPropertySource
  static void serverPort(DynamicPropertyRegistry registry) {
    registry.add("server.port", () -> PORT);
  }

  @Autowired
  private TicketAgentClient ticketAgentClient;

  @Test
  void testListFlights(CapturedOutput output) throws ListFlightsFault {
    assertThat(ticketAgentClient.listFlights("LAX", "SFO")).containsExactly(BigInteger.valueOf(101));

    // the client logs the request it sends and the response it receives, the endpoint the other way
    // around
    assertThat(output).contains("TicketAgent.REQ_OUT", "TicketAgent.REQ_IN",
        "TicketAgent.RESP_OUT", "TicketAgent.RESP_IN", "<flightNumber>101</flightNumber>");
  }

  @Test
  void testListFlightsFault(CapturedOutput output) {
    assertThatThrownBy(() -> ticketAgentClient.listFlights("XYZ", "SFO"))
        .isInstanceOfSatisfying(ListFlightsFault.class, fault -> {
          assertThat(fault).hasMessage("unknown city");
          assertThat(fault.getFaultInfo().getErrorMessage()).isEqualTo("no city named XYZ");
        });

    assertThat(output).contains("TicketAgent.FAULT_OUT", "TicketAgent.FAULT_IN",
        "<errorMessage>no city named XYZ</errorMessage>");
  }
}
```

Run the tests with `./mvnw test`. Here is the call for the unknown city: the request that the client sends, the request that the endpoint receives (pretty printed), the fault that the endpoint sends, and the fault that the client receives:

```text
2026-12-15T22:08:53.601+01:00  INFO 15152 --- [           main] o.a.cxf.services.TicketAgent.REQ_OUT     : REQ_OUT
    Address: http://localhost:17702/codenotfound/ws/ticketagent
    HttpMethod: POST
    Content-Type: text/xml
    ExchangeId: dc26a6a0-f8f9-48e4-9f70-bc8e2f62d2d3
    ServiceName: TicketAgentService
    PortName: TicketAgentPort
    PortTypeName: TicketAgent
    Headers: {SOAPAction="", Accept=*/*}
    Payload: <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/"><soap:Body><ns2:listFlightsRequest xmlns:ns2="http://example.org/TicketAgent.xsd"><travelDate>2026-12-24</travelDate><startCity>XYZ</startCity><endCity>SFO</endCity></ns2:listFlightsRequest></soap:Body></soap:Envelope>

2026-12-15T22:08:53.605+01:00  INFO 15152 --- [io-17702-exec-2] o.a.cxf.services.TicketAgent.REQ_IN      : REQ_IN
    Address: http://localhost:17702/codenotfound/ws/ticketagent
    HttpMethod: POST
    Content-Type: text/xml; charset=UTF-8
    ExchangeId: 8c46330d-8fe5-4251-9a10-2c11062c27a8
    ServiceName: TicketAgentService
    PortName: TicketAgentPort
    PortTypeName: TicketAgent
    Headers: {SOAPAction="", Accept=*/*, User-Agent=Apache-CXF/4.2.5, connection=Upgrade, HTTP2-Settings, content-type=text/xml; charset=UTF-8, Host=localhost:17702, HTTP2-Settings=AAEAAEAAAAIAAAAAAAMAAAAAAAQBAAAAAAUAAEAAAAYABgAA, Content-Length=288, Upgrade=h2c}
    Payload: <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/">
  <soap:Body>
    <ns2:listFlightsRequest xmlns:ns2="http://example.org/TicketAgent.xsd">
      <travelDate>2026-12-24</travelDate>
      <startCity>XYZ</startCity>
      <endCity>SFO</endCity>
    </ns2:listFlightsRequest>
  </soap:Body>
</soap:Envelope>


2026-12-15T22:08:53.609+01:00  INFO 15152 --- [io-17702-exec-2] o.a.cxf.services.TicketAgent.FAULT_OUT   : FAULT_OUT
    Content-Type: text/xml
    ResponseCode: 500
    ExchangeId: 8c46330d-8fe5-4251-9a10-2c11062c27a8
    ServiceName: TicketAgentService
    PortName: TicketAgentPort
    PortTypeName: TicketAgent
    Headers: {Content-Type=text/xml;charset=UTF-8}
    Payload: <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/">
  <soap:Body>
    <soap:Fault>
      <faultcode>soap:Server</faultcode>
      <faultstring>unknown city</faultstring>
      <detail>
        <ns2:listFlightsFault xmlns:ns2="http://example.org/TicketAgent.xsd">
          <errorMessage>no city named XYZ</errorMessage>
        </ns2:listFlightsFault>
      </detail>
    </soap:Fault>
  </soap:Body>
</soap:Envelope>


2026-12-15T22:08:53.624+01:00  INFO 15152 --- [           main] o.a.cxf.services.TicketAgent.FAULT_IN    : FAULT_IN
    Content-Type: text/xml;charset=UTF-8
    ResponseCode: 500
    ExchangeId: dc26a6a0-f8f9-48e4-9f70-bc8e2f62d2d3
    ServiceName: TicketAgentService
    PortName: TicketAgentPort
    PortTypeName: TicketAgent
    Headers: {date=Tue, 15 Dec 2026 21:08:53 GMT, connection=close, content-type=text/xml;charset=UTF-8, Content-Length=362}
    Payload: <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/"><soap:Body><soap:Fault><faultcode>soap:Server</faultcode><faultstring>unknown city</faultstring><detail><ns2:listFlightsFault xmlns:ns2="http://example.org/TicketAgent.xsd"><errorMessage>no city named XYZ</errorMessage></ns2:listFlightsFault></detail></soap:Fault></soap:Body></soap:Envelope>

[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.642 s -- in com.codenotfound.SpringCxfApplicationTest
```

A few things to note:

* The `ExchangeId` links the messages of one call on one side: the client's `REQ_OUT` and `FAULT_IN` share one, the endpoint's `REQ_IN` and `FAULT_OUT` another.
* A SOAP fault goes back with HTTP status code 500, as the SOAP 1.1 specification requires.
* The client logs on the `main` thread of the test, the endpoint on a thread of Tomcat (`http-nio-<port>-exec-<n>`, shortened in the log).

## Summary

You logged the SOAP messages of a client with the CXF logging interceptors, including the in fault chain for SOAP faults, and of an endpoint with the logging feature, and set the levels of the `org.apache.cxf.services` loggers in Spring Boot.

Next: log the SOAP messages without Spring Boot, with SLF4J and Logback configured by hand, in the [Apache CXF Logging with Logback Example](../cxf-jaxws-jetty-logging-logback/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/cxf-jaxws/issues).
