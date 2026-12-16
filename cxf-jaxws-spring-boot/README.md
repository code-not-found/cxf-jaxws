# Apache CXF Spring Boot Example

This guide walks you through the process of building a SOAP web service and a client with [Apache CXF](https://cxf.apache.org/) and [Spring Boot](https://spring.io/projects/spring-boot), starting from a WSDL file (contract first).

## What You Will Build

You will build a Hello World web service that receives a person's first and last name and answers with a greeting, plus a client that calls it. A test starts the service on an embedded Tomcat server and calls it with the client.

## What You Need

* About 15 minutes
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25.
* Nothing else: the Maven wrapper downloads Maven for you, and the service runs on the Tomcat server that is embedded in Spring Boot.

> [!TIP]
> If you want to learn more about Apache CXF, head over to the [Apache CXF tutorials page](../README.md).

## How It Fits Together

The client and the endpoint live in the same application, so that a single test can call the web service end to end. In a real project they usually run in different applications: the code is organized so that you can take only the [endpoint](#create-the-endpoint) or only the [client](#create-the-client) part.

```mermaid
flowchart TD
    A[HelloWorldClient] -->|Person| B[JAX-WS proxy]
    B -->|SOAP request over HTTP| C[CXFServlet]
    C -->|Person| D[HelloWorldImpl]
    D -->|Greeting| C
    C -->|SOAP response| B
    B -->|Greeting| A
```

The JAX-WS proxy and `HelloWorldImpl` both implement the `HelloWorldPortType` interface that CXF generates from the WSDL. The proxy turns a method call into a SOAP request, the `CXFServlet` turns the request back into a method call on `HelloWorldImpl`.

## The WSDL

With contract first, you start from the description of the service: the WSDL file. The Java code is generated from it, so the WSDL stays the single source of truth for both sides.

The below `helloworld.wsdl` in `src/main/resources/wsdl` defines a `sayHello` operation that takes a `person` element and returns a `greeting` element:

```xml
<?xml version="1.0"?>
<wsdl:definitions name="HelloWorld"
  targetNamespace="http://codenotfound.com/services/helloworld"
  xmlns:tns="http://codenotfound.com/services/helloworld" xmlns:types="http://codenotfound.com/types/helloworld"
  xmlns:soap="http://schemas.xmlsoap.org/wsdl/soap/" xmlns:wsdl="http://schemas.xmlsoap.org/wsdl/">

  <wsdl:types>
    <xsd:schema targetNamespace="http://codenotfound.com/types/helloworld"
      xmlns:xsd="http://www.w3.org/2001/XMLSchema" elementFormDefault="qualified"
      attributeFormDefault="unqualified" version="1.0">

      <xsd:element name="person">
        <xsd:complexType>
          <xsd:sequence>
            <xsd:element name="firstName" type="xsd:string" />
            <xsd:element name="lastName" type="xsd:string" />
          </xsd:sequence>
        </xsd:complexType>
      </xsd:element>

      <xsd:element name="greeting">
        <xsd:complexType>
          <xsd:sequence>
            <xsd:element name="greeting" type="xsd:string" />
          </xsd:sequence>
        </xsd:complexType>
      </xsd:element>
    </xsd:schema>
  </wsdl:types>

  <wsdl:message name="SayHelloRequest">
    <wsdl:part name="person" element="types:person" />
  </wsdl:message>

  <wsdl:message name="SayHelloResponse">
    <wsdl:part name="greeting" element="types:greeting" />
  </wsdl:message>

  <wsdl:portType name="HelloWorld_PortType">
    <wsdl:operation name="sayHello">
      <wsdl:input message="tns:SayHelloRequest" />
      <wsdl:output message="tns:SayHelloResponse" />
    </wsdl:operation>
  </wsdl:portType>

  <wsdl:binding name="HelloWorld_SoapBinding" type="tns:HelloWorld_PortType">
    <soap:binding style="document"
      transport="http://schemas.xmlsoap.org/soap/http" />
    <wsdl:operation name="sayHello">
      <soap:operation
        soapAction="http://codenotfound.com/services/helloworld/sayHello" />
      <wsdl:input>
        <soap:body use="literal" />
      </wsdl:input>
      <wsdl:output>
        <soap:body use="literal" />
      </wsdl:output>
    </wsdl:operation>
  </wsdl:binding>

  <wsdl:service name="HelloWorld_Service">
    <wsdl:documentation>Hello World service</wsdl:documentation>
    <wsdl:port name="HelloWorld_Port" binding="tns:HelloWorld_SoapBinding">
      <soap:address location="http://localhost:8080/codenotfound/ws/helloworld" />
    </wsdl:port>
  </wsdl:service>

</wsdl:definitions>
```

## General Project Overview

Tools used:

* Apache CXF 4.2
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The project has the following directory structure:

```text
cxf-jaxws-spring-boot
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
    │   │   │   └── HelloWorldClient.java
    │   │   └── endpoint
    │   │       ├── EndpointConfig.java
    │   │       └── HelloWorldImpl.java
    │   └── resources
    │       ├── application.yml
    │       └── wsdl
    │           └── helloworld.wsdl
    └── test/java/com/codenotfound
        └── SpringCxfApplicationTest.java
```

## Maven Setup

The project inherits its dependency and plugin versions from `spring-boot-starter-parent`. Apache CXF is not part of Spring Boot, so its version is set in the `cxf.version` property. CXF 4 uses the Jakarta namespace (`jakarta.jws`, `jakarta.xml.ws`), as Spring Boot 3 and later do.

* `cxf-spring-boot-starter-jaxws` is the [Spring Boot starter of CXF](https://cxf.apache.org/docs/springboot.html). It brings in the CXF JAX-WS runtime and `spring-boot-starter-web` (so the embedded Tomcat), and auto-configures the CXF bus and the `CXFServlet`.
* `spring-boot-starter-test` brings JUnit, AssertJ and the Spring Boot test support.
* The `spring-boot-maven-plugin` packages the application as one executable JAR and adds the `spring-boot:run` goal.
* The `cxf-codegen-plugin` runs the [wsdl2java](https://cxf.apache.org/docs/maven-cxf-codegen-plugin-wsdl-to-java.html) tool on our WSDL during the `generate-sources` phase.
* The `quiet-tests` profile hides JVM warnings in the test output on Java 24 and later. They come from the Mockito agent that `spring-boot-starter-test` loads, not from our code.

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
  xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
  <modelVersion>4.0.0</modelVersion>

  <parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>4.2.0</version>
    <relativePath /> <!-- lookup parent from repository -->
  </parent>

  <groupId>com.codenotfound</groupId>
  <artifactId>cxf-jaxws-spring-boot</artifactId>
  <version>0.0.1-SNAPSHOT</version>

  <name>cxf-jaxws-spring-boot</name>
  <description>Apache CXF Spring Boot Example</description>
  <url>https://github.com/code-not-found/cxf-jaxws/tree/master/cxf-jaxws-spring-boot</url>

  <properties>
    <java.version>25</java.version>
    <cxf.version>4.2.5</cxf.version>
  </properties>

  <dependencies>
    <dependency>
      <groupId>org.apache.cxf</groupId>
      <artifactId>cxf-spring-boot-starter-jaxws</artifactId>
      <version>${cxf.version}</version>
    </dependency>

    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-test</artifactId>
      <scope>test</scope>
    </dependency>
  </dependencies>

  <build>
    <plugins>
      <plugin>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-maven-plugin</artifactId>
      </plugin>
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
                  <wsdl>${project.basedir}/src/main/resources/wsdl/helloworld.wsdl</wsdl>
                  <wsdlLocation>classpath:wsdl/helloworld.wsdl</wsdlLocation>
                </wsdlOption>
              </wsdlOptions>
            </configuration>
          </execution>
        </executions>
      </plugin>
    </plugins>
  </build>

  <profiles>
    <profile>
      <!-- hides JVM warnings in the test output that are not caused by our code: the Mockito agent
        being loaded dynamically and the class data sharing warning it causes -->
      <id>quiet-tests</id>
      <activation>
        <jdk>[24,)</jdk>
      </activation>
      <properties>
        <argLine>-Xshare:off -XX:+EnableDynamicAgentLoading</argLine>
      </properties>
    </profile>
  </profiles>

</project>
```

The `<wsdlLocation>` is the location that the generated code uses to find the WSDL at runtime. A `classpath:` location keeps working when the application runs from a JAR, an absolute file path would not.

Generate the Java code with the following command:

```bash
./mvnw generate-sources
```

CXF writes the generated classes to `target/generated-sources/cxf`, and Maven adds that folder to the sources to compile:

* `HelloWorldPortType`: the service interface, one method per WSDL operation.
* `HelloWorldService`: a JAX-WS service class, a way to create a client that we don't use here.
* `Person`, `Greeting` and `ObjectFactory`: JAXB classes for the XML elements in the schema.

> [!NOTE]
> The generated classes are not in the repository: the build creates them. Their packages come from the target namespaces: `com.codenotfound.services.helloworld` from the WSDL (`http://codenotfound.com/services/helloworld`), and `com.codenotfound.types.helloworld` from the schema (`http://codenotfound.com/types/helloworld`). If your IDE reports these packages as missing, run `./mvnw generate-sources` and reload the Maven project in the IDE.

## The Spring Boot Application

`SpringCxfApplication` starts Spring Boot, which in turn starts the embedded Tomcat server and runs the auto-configuration of the CXF starter.

```java
package com.codenotfound;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class SpringCxfApplication {

  public static void main(String[] args) {
    SpringApplication.run(SpringCxfApplication.class, args);
  }
}
```

The configuration lives in `src/main/resources/application.yml`:

```yaml
server:
  port: 8080

cxf:
  # base path of the CXF servlet: all web services are available under this path
  path: /codenotfound/ws

app:
  helloworld:
    # address of the Hello World web service, used by the client
    address: http://localhost:${server.port}/codenotfound/ws/helloworld

logging:
  level:
    root: WARN
    com.codenotfound: INFO
```

* `server.port` is the port of the embedded Tomcat server.
* `cxf.path` is the path that the auto-configured `CXFServlet` listens on. The default is `/services`.
* `app.helloworld.address` is our own property: the address that the client calls. It refers to `server.port`, so client and endpoint stay in sync.
* `logging.level` keeps the output short: only our own classes log at `INFO`.

## Create the Endpoint

The CXF starter auto-configures the following beans, so you don't have to set them up yourself:

| Bean | Used by | Configured by |
| --- | --- | --- |
| `SpringBus` (the CXF `Bus`) | every CXF endpoint and client in the application | nothing to configure in this example |
| `CXFServlet`, registered at `cxf.path` + `/*` | incoming SOAP requests | `cxf.path`, `cxf.servlet.*` |

The [CXF bus](https://cxf.apache.org/docs/cxf-architecture.html#CXFArchitecture-Bus) is the backbone of CXF: it holds the shared configuration and the extensions, such as the transports. The endpoint itself is our job. `EndpointConfig` creates it from the bus and the `HelloWorldImpl` implementation, and publishes it at `/helloworld`. Together with `cxf.path` this gives the address `http://localhost:8080/codenotfound/ws/helloworld`.

```java
package com.codenotfound.endpoint;

import org.apache.cxf.Bus;
import org.apache.cxf.jaxws.EndpointImpl;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class EndpointConfig {

  @Bean
  public EndpointImpl helloWorldEndpoint(Bus bus) {
    EndpointImpl endpoint = new EndpointImpl(bus, new HelloWorldImpl());
    endpoint.publish("/helloworld");

    return endpoint;
  }
}
```

`HelloWorldImpl` implements the generated `HelloWorldPortType` interface: it builds a greeting from the name of the person it receives.

```java
package com.codenotfound.endpoint;

import jakarta.jws.WebService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.codenotfound.services.helloworld.HelloWorldPortType;
import com.codenotfound.types.helloworld.Greeting;
import com.codenotfound.types.helloworld.Person;

@WebService(endpointInterface = "com.codenotfound.services.helloworld.HelloWorldPortType",
    targetNamespace = "http://codenotfound.com/services/helloworld",
    serviceName = "HelloWorld_Service", portName = "HelloWorld_Port",
    wsdlLocation = "classpath:wsdl/helloworld.wsdl")
public class HelloWorldImpl implements HelloWorldPortType {

  private static final Logger LOGGER = LoggerFactory.getLogger(HelloWorldImpl.class);

  @Override
  public Greeting sayHello(Person person) {
    LOGGER.info("Endpoint received person[firstName={},lastName={}]", person.getFirstName(),
        person.getLastName());

    Greeting greeting = new Greeting();
    greeting.setGreeting("Hello " + person.getFirstName() + " " + person.getLastName() + "!");

    LOGGER.info("Endpoint sending greeting='{}'", greeting.getGreeting());
    return greeting;
  }
}
```

> [!IMPORTANT]
> Don't leave out the [`@WebService`](https://jakarta.ee/specifications/web-services-metadata/3.0/apidocs/jakarta.jws/jakarta/jws/WebService.html) annotation. Without it, the service still works, but CXF builds a new WSDL from the Java class (a `HelloWorldImplService` in the namespace `http://endpoint.codenotfound.com/`) and publishes that one instead of our contract. The annotation points CXF to the original WSDL and names the service and the port in it. The test below checks that the published WSDL is ours.

## Create the Client

CXF's `JaxWsProxyFactoryBean` creates a client proxy that implements a service interface. `ClientConfig` creates one for `HelloWorldPortType` that sends its requests to the address in `app.helloworld.address`:

```java
package com.codenotfound.client;

import org.apache.cxf.jaxws.JaxWsProxyFactoryBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.codenotfound.services.helloworld.HelloWorldPortType;

@Configuration
public class ClientConfig {

  @Bean
  public HelloWorldPortType helloWorldProxy(@Value("${app.helloworld.address}") String address) {
    JaxWsProxyFactoryBean jaxWsProxyFactoryBean = new JaxWsProxyFactoryBean();
    jaxWsProxyFactoryBean.setServiceClass(HelloWorldPortType.class);
    jaxWsProxyFactoryBean.setAddress(address);

    return jaxWsProxyFactoryBean.create(HelloWorldPortType.class);
  }
}
```

`HelloWorldClient` gets the proxy injected through its constructor. Its `sayHello()` method creates a `Person`, calls the web service as if it were a local method, and returns the text of the `Greeting`:

```java
package com.codenotfound.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.codenotfound.services.helloworld.HelloWorldPortType;
import com.codenotfound.types.helloworld.Greeting;
import com.codenotfound.types.helloworld.Person;

@Component
public class HelloWorldClient {

  private static final Logger LOGGER = LoggerFactory.getLogger(HelloWorldClient.class);

  private final HelloWorldPortType helloWorldProxy;

  public HelloWorldClient(HelloWorldPortType helloWorldProxy) {
    this.helloWorldProxy = helloWorldProxy;
  }

  public String sayHello(String firstName, String lastName) {
    Person person = new Person();
    person.setFirstName(firstName);
    person.setLastName(lastName);

    LOGGER.info("Client sending person[firstName={},lastName={}]", firstName, lastName);
    Greeting greeting = helloWorldProxy.sayHello(person);

    LOGGER.info("Client received greeting='{}'", greeting.getGreeting());
    return greeting.getGreeting();
  }
}
```

## Test the Client and the Endpoint

`SpringCxfApplicationTest` starts the whole application with `@SpringBootTest`. `WebEnvironment.DEFINED_PORT` starts Tomcat on `server.port`, which the `@DynamicPropertySource` method sets to a free port. That way the test also runs when something else uses port 8080, and `app.helloworld.address` follows along.

* `testSayHello()` calls the service through the client.
* `testWsdlIsExposed()` downloads the WSDL from the `?wsdl` address. CXF serves our `HelloWorld_Service` and replaces the address in it by the real one.

```java
package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.TestSocketUtils;
import org.springframework.web.client.RestClient;

import com.codenotfound.client.HelloWorldClient;

@SpringBootTest(webEnvironment = WebEnvironment.DEFINED_PORT)
class SpringCxfApplicationTest {

  // a free port instead of 8080, so the test also runs when something else uses port 8080
  private static final int PORT = TestSocketUtils.findAvailableTcpPort();

  @DynamicPropertySource
  static void serverPort(DynamicPropertyRegistry registry) {
    registry.add("server.port", () -> PORT);
  }

  @Autowired
  private HelloWorldClient helloWorldClient;

  @Value("${app.helloworld.address}")
  private String address;

  @Test
  void testSayHello() {
    assertThat(helloWorldClient.sayHello("John", "Doe")).isEqualTo("Hello John Doe!");
  }

  @Test
  void testWsdlIsExposed() {
    String wsdl = RestClient.create().get().uri(address + "?wsdl").retrieve().body(String.class);

    assertThat(wsdl).contains("<wsdl:service name=\"HelloWorld_Service\">")
        .contains("<soap:address location=\"" + address + "\"/>");
  }
}
```

Run the tests with the following command in the project folder:

```bash
./mvnw test
```

The output shows the request and the response passing through the client and the endpoint:

```text
 :: Spring Boot ::                (v4.2.0)

2026-12-15T21:51:41.447+01:00  INFO 48348 --- [           main] c.codenotfound.SpringCxfApplicationTest  : Starting SpringCxfApplicationTest using Java 25.0.5.1 with PID 48348
2026-12-15T21:51:41.448+01:00  INFO 48348 --- [           main] c.codenotfound.SpringCxfApplicationTest  : No active profile set, falling back to 1 default profile: "default"
2026-12-15T21:51:42.851+01:00  INFO 48348 --- [           main] c.codenotfound.SpringCxfApplicationTest  : Started SpringCxfApplicationTest in 1.607 seconds (process running for 2.439)
2026-12-15T21:51:43.237+01:00  INFO 48348 --- [           main] c.codenotfound.client.HelloWorldClient   : Client sending person[firstName=John,lastName=Doe]
2026-12-15T21:51:43.442+01:00  INFO 48348 --- [io-29284-exec-1] c.codenotfound.endpoint.HelloWorldImpl   : Endpoint received person[firstName=John,lastName=Doe]
2026-12-15T21:51:43.443+01:00  INFO 48348 --- [io-29284-exec-1] c.codenotfound.endpoint.HelloWorldImpl   : Endpoint sending greeting='Hello John Doe!'
2026-12-15T21:51:43.459+01:00  INFO 48348 --- [           main] c.codenotfound.client.HelloWorldClient   : Client received greeting='Hello John Doe!'
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.627 s -- in com.codenotfound.SpringCxfApplicationTest
[INFO] Results:
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

## Run the Web Service

To start the application and keep the endpoint running, execute:

```bash
./mvnw spring-boot:run
```

Open [http://localhost:8080/codenotfound/ws/](http://localhost:8080/codenotfound/ws/) in a browser: CXF lists the available services with their address and a link to their WSDL, here [http://localhost:8080/codenotfound/ws/helloworld?wsdl](http://localhost:8080/codenotfound/ws/helloworld?wsdl).

You can call the service with any SOAP client, for example [SoapUI](https://www.soapui.org/), or with `curl`:

```bash
curl -H "Content-Type: text/xml" -d '<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:hel="http://codenotfound.com/types/helloworld"><soapenv:Body><hel:person><hel:firstName>Jane</hel:firstName><hel:lastName>Doe</hel:lastName></hel:person></soapenv:Body></soapenv:Envelope>' http://localhost:8080/codenotfound/ws/helloworld
```

The endpoint answers with the greeting:

```text
<soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/"><soap:Body><greeting xmlns="http://codenotfound.com/types/helloworld"><greeting>Hello Jane Doe!</greeting></greeting></soap:Body></soap:Envelope>
```

## Summary

You generated the code for a SOAP web service from a WSDL with the `cxf-codegen-plugin`, published the endpoint and created a client with the CXF Spring Boot starter, and tested them end to end.

Next: build the same service without Spring Boot, as a WAR with a Spring XML configuration, in the [Apache CXF Contract First Example](../cxf-jaxws-jetty-xml-config/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/cxf-jaxws/issues).
