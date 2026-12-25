# Apache CXF Contract First Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/cxf-jaxws-jetty-xml-config/)._

This guide walks you through the process of building a contract first SOAP web service and client with [Apache CXF](https://cxf.apache.org/), without Spring Boot: the web service is a WAR file with a Spring XML configuration, and runs on [Jetty](https://jetty.org/).

## What You Will Build

You will build the Hello World web service of the [Apache CXF Spring Boot Example](../cxf-jaxws-spring-boot/README.md) again: it receives a person's first and last name and answers with a greeting. This time the service is a web application (WAR) that any servlet container can run, and the client is configured in Spring XML. A unit test calls the service on an embedded Jetty server, and an integration test calls it after deploying the WAR on Jetty.

## What You Need

* About 12 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25.
* Nothing else: the Maven wrapper downloads Maven for you, and the Jetty Maven plugin runs the WAR.

> [!TIP]
> If you want to learn more about Apache CXF, head over to the [Apache CXF tutorials page](../README.md).

## Contract First or Code First

You can build a web service in two ways:

1. **Contract first**: start with a WSDL and generate the Java code from it.
2. **Code first**: start with Java classes and let the framework create the WSDL.

Contract first takes a bit more work up front, but the contract is designed for the clients instead of following the Java code: a refactoring in the service can't change the contract by accident, and clients in other languages work from the same WSDL. This example is contract first, with the same `helloworld.wsdl` as the Spring Boot example:

```xml
  <wsdl:portType name="HelloWorld_PortType">
    <wsdl:operation name="sayHello">
      <wsdl:input message="tns:SayHelloRequest" />
      <wsdl:output message="tns:SayHelloResponse" />
    </wsdl:operation>
  </wsdl:portType>
```

The `sayHello` operation takes a `person` element with a `firstName` and a `lastName`, and returns a `greeting` element.

## How It Fits Together

```mermaid
flowchart TD
    A[HelloWorldClient] -->|Person| B[JAX-WS proxy<br/>client-context.xml]
    B -->|SOAP request over HTTP| C[CXFServlet<br/>web.xml]
    C -->|Person| D[HelloWorldImpl<br/>endpoint-context.xml]
    D -->|Greeting| C
    C -->|SOAP response| B
    B -->|Greeting| A
```

The endpoint side is the web application: `web.xml` starts Spring with `endpoint-context.xml` and passes the SOAP requests to the `CXFServlet`. The client side only needs `client-context.xml`, so it can run in any Java application.

## General Project Overview

Tools used:

* Apache CXF 4.2
* Spring Framework 7.1
* Jetty 12.1
* SLF4J 2.0
* Logback 1.6
* JUnit 6.1
* AssertJ 3.27
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The project has the following directory structure:

```text
cxf-jaxws-jetty-xml-config
├── .mvn/wrapper/maven-wrapper.properties
├── mvnw
├── mvnw.cmd
├── pom.xml
└── src
    ├── main
    │   ├── java/com/codenotfound
    │   │   ├── client
    │   │   │   └── HelloWorldClient.java
    │   │   └── endpoint
    │   │       └── HelloWorldImpl.java
    │   ├── resources
    │   │   ├── client.properties
    │   │   ├── logback.xml
    │   │   ├── spring
    │   │   │   ├── client-context.xml
    │   │   │   └── endpoint-context.xml
    │   │   └── wsdl
    │   │       └── helloworld.wsdl
    │   └── webapp/WEB-INF
    │       └── web.xml
    └── test/java/com/codenotfound
        ├── HelloWorldIT.java
        └── client
            └── HelloWorldClientTest.java
```

## Maven Setup

Without Spring Boot, the `pom.xml` sets every version itself, in the `<properties>`. The Spring and JUnit BOMs (bill of materials) keep the versions of their modules in line, so the Spring and JUnit dependencies need no version of their own.

The dependencies:

* `cxf-rt-frontend-jaxws` is the CXF implementation of JAX-WS, and `cxf-rt-transports-http` contains the `CXFServlet`.
* `spring-context` reads the Spring XML files, `spring-web` contains the `ContextLoaderListener` that starts them in the web application.
* `slf4j-api` and `logback-classic` for logging. CXF finds SLF4J on the classpath and logs through it too.
* For the tests: `cxf-rt-transports-http-jetty` to publish the endpoint on an embedded Jetty server in the unit test, `spring-test` to load the Spring XML configuration in the tests, JUnit and AssertJ.

The plugins:

* The `cxf-codegen-plugin` runs [wsdl2java](https://cxf.apache.org/docs/maven-cxf-codegen-plugin-wsdl-to-java.html) on the WSDL, as in the Spring Boot example. It runs in a JVM of its own, which finds Logback on the classpath but not yet our `logback.xml` (Maven copies it to `target/classes` later in the build). Without a configuration Logback logs everything, so `additionalJvmArgs` points it to the file.
* The `jetty-ee11-maven-plugin` runs the WAR on Jetty 12.1, in its [Jakarta EE 11](https://jakarta.ee/specifications/platform/11/) environment (Servlet 6.1, the version of our `web.xml`). `./mvnw jetty:run` starts it by hand.
* Around the integration test, the `start-war` goal deploys the WAR on Jetty before the test, and `stop` stops Jetty afterwards. The `build-helper-maven-plugin` reserves two free ports for it, so that the build also works when port 8080 is in use. The `maven-failsafe-plugin` runs the `*IT` classes and passes the address of the service on that port as the `app.helloworld.address` system property.

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
  xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
  <modelVersion>4.0.0</modelVersion>

  <groupId>com.codenotfound</groupId>
  <artifactId>cxf-jaxws-jetty-xml-config</artifactId>
  <version>0.0.1-SNAPSHOT</version>
  <packaging>war</packaging>

  <name>cxf-jaxws-jetty-xml-config</name>
  <description>Apache CXF Contract First Example</description>
  <url>https://github.com/code-not-found/cxf-jaxws/tree/master/cxf-jaxws-jetty-xml-config</url>

  <properties>
    <java.version>25</java.version>
    <maven.compiler.release>${java.version}</maven.compiler.release>
    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>

    <cxf.version>4.2.5</cxf.version>
    <spring.version>7.1.1</spring.version>
    <jetty.version>12.1.16</jetty.version>
    <slf4j.version>2.0.20</slf4j.version>
    <logback.version>1.6.10</logback.version>

    <junit.version>6.1.3</junit.version>
    <assertj.version>3.27.7</assertj.version>

    <maven-compiler-plugin.version>3.16.0</maven-compiler-plugin.version>
    <maven-war-plugin.version>3.5.1</maven-war-plugin.version>
    <maven-surefire-plugin.version>3.7.0</maven-surefire-plugin.version>
    <maven-failsafe-plugin.version>3.7.0</maven-failsafe-plugin.version>
    <build-helper-maven-plugin.version>3.9.0</build-helper-maven-plugin.version>
  </properties>

  <dependencyManagement>
    <dependencies>
      <dependency>
        <groupId>org.springframework</groupId>
        <artifactId>spring-framework-bom</artifactId>
        <version>${spring.version}</version>
        <type>pom</type>
        <scope>import</scope>
      </dependency>
      <dependency>
        <groupId>org.junit</groupId>
        <artifactId>junit-bom</artifactId>
        <version>${junit.version}</version>
        <type>pom</type>
        <scope>import</scope>
      </dependency>
    </dependencies>
  </dependencyManagement>

  <dependencies>
    <!-- the JAX-WS runtime and the CXFServlet -->
    <dependency>
      <groupId>org.apache.cxf</groupId>
      <artifactId>cxf-rt-frontend-jaxws</artifactId>
      <version>${cxf.version}</version>
    </dependency>
    <dependency>
      <groupId>org.apache.cxf</groupId>
      <artifactId>cxf-rt-transports-http</artifactId>
      <version>${cxf.version}</version>
    </dependency>
    <!-- reads the Spring XML configuration, and starts it in the web application -->
    <dependency>
      <groupId>org.springframework</groupId>
      <artifactId>spring-context</artifactId>
    </dependency>
    <dependency>
      <groupId>org.springframework</groupId>
      <artifactId>spring-web</artifactId>
    </dependency>
    <!-- logging -->
    <dependency>
      <groupId>org.slf4j</groupId>
      <artifactId>slf4j-api</artifactId>
      <version>${slf4j.version}</version>
    </dependency>
    <dependency>
      <groupId>ch.qos.logback</groupId>
      <artifactId>logback-classic</artifactId>
      <version>${logback.version}</version>
    </dependency>

    <!-- an embedded Jetty, so the unit test can publish the endpoint without a servlet container -->
    <dependency>
      <groupId>org.apache.cxf</groupId>
      <artifactId>cxf-rt-transports-http-jetty</artifactId>
      <version>${cxf.version}</version>
      <scope>test</scope>
    </dependency>
    <dependency>
      <groupId>org.springframework</groupId>
      <artifactId>spring-test</artifactId>
      <scope>test</scope>
    </dependency>
    <dependency>
      <groupId>org.junit.jupiter</groupId>
      <artifactId>junit-jupiter</artifactId>
      <scope>test</scope>
    </dependency>
    <dependency>
      <groupId>org.assertj</groupId>
      <artifactId>assertj-core</artifactId>
      <version>${assertj.version}</version>
      <scope>test</scope>
    </dependency>
  </dependencies>

  <build>
    <plugins>
      <plugin>
        <groupId>org.apache.maven.plugins</groupId>
        <artifactId>maven-compiler-plugin</artifactId>
        <version>${maven-compiler-plugin.version}</version>
      </plugin>
      <plugin>
        <groupId>org.apache.maven.plugins</groupId>
        <artifactId>maven-war-plugin</artifactId>
        <version>${maven-war-plugin.version}</version>
      </plugin>
      <plugin>
        <groupId>org.apache.maven.plugins</groupId>
        <artifactId>maven-surefire-plugin</artifactId>
        <version>${maven-surefire-plugin.version}</version>
      </plugin>
      <!-- generates the Java code from the WSDL -->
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
              <!-- wsdl2java runs in its own JVM, with Logback on the classpath but without our
                logback.xml (copied later in the build): without it, Logback logs everything -->
              <additionalJvmArgs>-Dlogback.configurationFile=${project.basedir}/src/main/resources/logback.xml</additionalJvmArgs>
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
      <!-- picks free ports for the Jetty of the integration test -->
      <plugin>
        <groupId>org.codehaus.mojo</groupId>
        <artifactId>build-helper-maven-plugin</artifactId>
        <version>${build-helper-maven-plugin.version}</version>
        <executions>
          <execution>
            <id>reserve-ports</id>
            <phase>pre-integration-test</phase>
            <goals>
              <goal>reserve-network-port</goal>
            </goals>
            <configuration>
              <portNames>
                <portName>jetty.http.port</portName>
                <portName>jetty.stop.port</portName>
              </portNames>
            </configuration>
          </execution>
        </executions>
      </plugin>
      <!-- runs the WAR on Jetty: ./mvnw jetty:run, and around the integration test -->
      <plugin>
        <groupId>org.eclipse.jetty.ee11</groupId>
        <artifactId>jetty-ee11-maven-plugin</artifactId>
        <version>${jetty.version}</version>
        <executions>
          <!-- deploys the WAR on Jetty, in the Maven process, before the integration test -->
          <execution>
            <id>start-jetty</id>
            <phase>pre-integration-test</phase>
            <goals>
              <goal>start-war</goal>
            </goals>
            <configuration>
              <httpConnector>
                <port>${jetty.http.port}</port>
              </httpConnector>
              <stopPort>${jetty.stop.port}</stopPort>
              <stopKey>stop-jetty</stopKey>
            </configuration>
          </execution>
          <!-- and stops it afterwards -->
          <execution>
            <id>stop-jetty</id>
            <phase>post-integration-test</phase>
            <goals>
              <goal>stop</goal>
            </goals>
            <configuration>
              <stopPort>${jetty.stop.port}</stopPort>
              <stopKey>stop-jetty</stopKey>
              <stopWait>10</stopWait>
            </configuration>
          </execution>
        </executions>
      </plugin>
      <!-- runs the integration tests (*IT classes) against the WAR on Jetty -->
      <plugin>
        <groupId>org.apache.maven.plugins</groupId>
        <artifactId>maven-failsafe-plugin</artifactId>
        <version>${maven-failsafe-plugin.version}</version>
        <executions>
          <execution>
            <goals>
              <goal>integration-test</goal>
              <goal>verify</goal>
            </goals>
          </execution>
        </executions>
        <configuration>
          <systemPropertyVariables>
            <app.helloworld.address>http://localhost:${jetty.http.port}/codenotfound/ws/helloworld</app.helloworld.address>
          </systemPropertyVariables>
        </configuration>
      </plugin>
    </plugins>
  </build>

</project>
```

## Create the Endpoint

`HelloWorldImpl` is the same class as in the Spring Boot example: it implements the generated `HelloWorldPortType` interface, and its `@WebService` annotation makes CXF publish our WSDL instead of one generated from the Java class.

```java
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

Instead of a `@Configuration` class, `src/main/resources/spring/endpoint-context.xml` publishes it. CXF has its own [Spring XML namespaces](https://cxf.apache.org/docs/jax-ws-configuration.html): the `<jaxws:endpoint>` element does what `EndpointImpl` did in Java. The imported `META-INF/cxf/cxf.xml` comes with CXF and defines the CXF bus.

```xml
<?xml version="1.0" encoding="UTF-8"?>
<beans xmlns="http://www.springframework.org/schema/beans"
  xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
  xmlns:jaxws="http://cxf.apache.org/jaxws"
  xsi:schemaLocation="
    http://www.springframework.org/schema/beans https://www.springframework.org/schema/beans/spring-beans.xsd
    http://cxf.apache.org/jaxws http://cxf.apache.org/schemas/jaxws.xsd">

  <!-- the CXF bus and the transports, shared by all endpoints -->
  <import resource="classpath:META-INF/cxf/cxf.xml" />

  <!-- publishes HelloWorldImpl at <CXFServlet path>/helloworld -->
  <jaxws:endpoint id="helloWorldEndpoint"
    implementor="com.codenotfound.endpoint.HelloWorldImpl" address="/helloworld" />

</beans>
```

The `address` is relative: it is added to the path of the `CXFServlet`. That servlet, and the Spring context, are set up in the deployment descriptor `src/main/webapp/WEB-INF/web.xml`, the job that the CXF Spring Boot starter did for us in the previous example:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<web-app xmlns="https://jakarta.ee/xml/ns/jakartaee"
  xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
  xsi:schemaLocation="https://jakarta.ee/xml/ns/jakartaee https://jakarta.ee/xml/ns/jakartaee/web-app_6_1.xsd"
  version="6.1">

  <!-- the Spring XML configuration that the ContextLoaderListener starts with the application -->
  <context-param>
    <param-name>contextConfigLocation</param-name>
    <param-value>classpath:spring/endpoint-context.xml</param-value>
  </context-param>

  <listener>
    <listener-class>org.springframework.web.context.ContextLoaderListener</listener-class>
  </listener>

  <!-- passes the SOAP requests to the endpoints of the CXF bus in the Spring context -->
  <servlet>
    <servlet-name>cxf</servlet-name>
    <servlet-class>org.apache.cxf.transport.servlet.CXFServlet</servlet-class>
    <load-on-startup>1</load-on-startup>
  </servlet>

  <servlet-mapping>
    <servlet-name>cxf</servlet-name>
    <url-pattern>/codenotfound/ws/*</url-pattern>
  </servlet-mapping>

</web-app>
```

* The `ContextLoaderListener` starts the Spring context of `contextConfigLocation` when the web application starts.
* The `CXFServlet` finds the CXF bus in that Spring context, and with it the endpoints.
* The `servlet-mapping` makes the `CXFServlet` handle everything under `/codenotfound/ws`, so the endpoint is available at `/codenotfound/ws/helloworld`.

## Create the Client

`src/main/resources/spring/client-context.xml` creates the client side. The `<jaxws:client>` element creates a JAX-WS proxy for `HelloWorldPortType`, as `JaxWsProxyFactoryBean` did in Java, and `HelloWorldClient` gets it through its constructor:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<beans xmlns="http://www.springframework.org/schema/beans"
  xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
  xmlns:context="http://www.springframework.org/schema/context"
  xmlns:jaxws="http://cxf.apache.org/jaxws"
  xsi:schemaLocation="
    http://www.springframework.org/schema/beans https://www.springframework.org/schema/beans/spring-beans.xsd
    http://www.springframework.org/schema/context https://www.springframework.org/schema/context/spring-context.xsd
    http://cxf.apache.org/jaxws http://cxf.apache.org/schemas/jaxws.xsd">

  <!-- resolves the ${...} placeholders: from system properties first, then from client.properties -->
  <context:property-placeholder location="classpath:client.properties" />

  <!-- a JAX-WS proxy that sends the calls on HelloWorldPortType to the web service -->
  <jaxws:client id="helloWorldProxy"
    serviceClass="com.codenotfound.services.helloworld.HelloWorldPortType"
    address="${app.helloworld.address}" />

  <bean id="helloWorldClient" class="com.codenotfound.client.HelloWorldClient">
    <constructor-arg ref="helloWorldProxy" />
  </bean>

</beans>
```

The address of the service comes from `src/main/resources/client.properties`:

```properties
# address of the Hello World web service, used by the client
app.helloworld.address=http://localhost:8080/codenotfound/ws/helloworld
```

The property placeholder looks in the system properties and the environment variables before it looks in `client.properties`. That is how the integration test points the client to the Jetty port that the build reserved: Failsafe sets `app.helloworld.address` as a system property.

`HelloWorldClient` is the class of the Spring Boot example without the `@Component` annotation: it is a bean of the XML file instead.

```java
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

The unit test `HelloWorldClientTest` doesn't need a servlet container. `Endpoint.publish()` is the standard [JAX-WS API](https://jakarta.ee/specifications/xml-web-services/4.0/) to publish a web service at an address: CXF implements it by starting an embedded Jetty server, from the `cxf-rt-transports-http-jetty` test dependency. The address uses a free port.

`@SpringJUnitConfig` loads `client-context.xml`, and `@DynamicPropertySource` sets `app.helloworld.address` to the address of the published endpoint. Like a system property, it wins over `client.properties`.

```java
package com.codenotfound.client;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.xml.ws.Endpoint;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.util.TestSocketUtils;

import com.codenotfound.endpoint.HelloWorldImpl;

@SpringJUnitConfig(locations = "classpath:spring/client-context.xml")
class HelloWorldClientTest {

  private static final String ADDRESS =
      "http://localhost:" + TestSocketUtils.findAvailableTcpPort() + "/codenotfound/ws/helloworld";

  private static Endpoint endpoint;

  @Autowired
  private HelloWorldClient helloWorldClient;

  @DynamicPropertySource
  static void helloWorldAddress(DynamicPropertyRegistry registry) {
    registry.add("app.helloworld.address", () -> ADDRESS);
  }

  @BeforeAll
  static void publishEndpoint() {
    // the standard JAX-WS API: CXF publishes the endpoint on an embedded Jetty server
    endpoint = Endpoint.publish(ADDRESS, new HelloWorldImpl());
  }

  @AfterAll
  static void stopEndpoint() {
    endpoint.stop();
  }

  @Test
  void testSayHello() {
    assertThat(helloWorldClient.sayHello("Jane", "Doe")).isEqualTo("Hello Jane Doe!");
  }
}
```

The integration test `HelloWorldIT` tests the real deployment: the WAR, with its `web.xml` and `endpoint-context.xml`, on Jetty. It uses the same client configuration, with the address from the system property, and also checks that the service publishes our WSDL.

```java
package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.web.client.RestClient;

import com.codenotfound.client.HelloWorldClient;

// runs against the WAR on Jetty; the Failsafe plugin passes its address as a system property
@SpringJUnitConfig(locations = "classpath:spring/client-context.xml")
class HelloWorldIT {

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

Run both with the following command in the project folder:

```bash
./mvnw verify
```

The unit test runs first, then Maven packages the WAR, deploys it on Jetty and runs the integration test (shortened output):

```text
[INFO] Running com.codenotfound.client.HelloWorldClientTest
21:59:33.114 INFO  [main] c.c.client.HelloWorldClient - Client sending person[firstName=Jane,lastName=Doe]
21:59:33.337 INFO  [qtp1742633625-55] c.c.endpoint.HelloWorldImpl - Endpoint received person[firstName=Jane,lastName=Doe]
21:59:33.338 INFO  [qtp1742633625-55] c.c.endpoint.HelloWorldImpl - Endpoint sending greeting='Hello Jane Doe!'
21:59:33.353 INFO  [main] c.c.client.HelloWorldClient - Client received greeting='Hello Jane Doe!'
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.325 s -- in com.codenotfound.client.HelloWorldClientTest
[INFO] Reserved port 51988 for jetty.http.port
[INFO] Reserved port 51989 for jetty.stop.port
[INFO] jetty-12.1.16; built: 2026-12-02T05:03:45.067Z; git: dce2fbc10abcc2da9f2bbbe3cebbc319102b21a8; jvm 25.0.5.1+2-LTS
[WARNING] The XML schema [XMLSchema.dtd] could not be found. This is very likely to break XML validation if XML validation is enabled.
[WARNING] The XML schema [datatypes.dtd] could not be found. This is very likely to break XML validation if XML validation is enabled.
[WARNING] The XML schema [xml.xsd] could not be found. This is very likely to break XML validation if XML validation is enabled.
[INFO] Initializing Spring root WebApplicationContext
[INFO] Started oejs.ServerConnector@7734695d{HTTP/1.1, (http/1.1)}{0.0.0.0:51988}
[INFO] Running com.codenotfound.HelloWorldIT
21:59:38.388 INFO  [main] c.c.client.HelloWorldClient - Client sending person[firstName=John,lastName=Doe]
21:59:38.700 INFO  [qtp712217251-85] c.c.endpoint.HelloWorldImpl - Endpoint received person[firstName=John,lastName=Doe]
21:59:38.702 INFO  [qtp712217251-85] c.c.endpoint.HelloWorldImpl - Endpoint sending greeting='Hello John Doe!'
21:59:38.762 INFO  [main] c.c.client.HelloWorldClient - Client received greeting='Hello John Doe!'
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.259 s -- in com.codenotfound.HelloWorldIT
[INFO] Waiting 10 seconds for jetty 48416 to stop
[INFO] Performing `forced stop` command
[INFO] Stopped oejs.Server@734a2c17{STOPPING}[12.1.16,sto=0]
[INFO] BUILD SUCCESS
```

A few lines need some explanation:

* The three warnings about XML schemas come from the JSP support of Jetty. It looks for files that it only needs to validate XML files, which it doesn't do by default. The warnings don't affect the application.
* Jetty runs in the Maven process, so the `stop` goal can't end a process: it sends the `stopKey` to the `stopPort` and waits, at most the 10 seconds of `stopWait`, until Jetty has stopped. The log calls this a `forced stop`.
* The endpoint logs on a thread of the Jetty thread pool (`qtp...`), the client on the `main` thread of the test.

## Run the Web Service

To start Jetty with the web application and keep it running, execute:

```bash
./mvnw jetty:run
```

Jetty listens on port 8080. Open [http://localhost:8080/codenotfound/ws/](http://localhost:8080/codenotfound/ws/) for the CXF service list, or call the service with `curl`:

```bash
curl -H "Content-Type: text/xml" -d '<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:hel="http://codenotfound.com/types/helloworld"><soapenv:Body><hel:person><hel:firstName>Jane</hel:firstName><hel:lastName>Doe</hel:lastName></hel:person></soapenv:Body></soapenv:Envelope>' http://localhost:8080/codenotfound/ws/helloworld
```

The endpoint answers with the greeting:

```text
<soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/"><soap:Body><greeting xmlns="http://codenotfound.com/types/helloworld"><greeting>Hello Jane Doe!</greeting></greeting></soap:Body></soap:Envelope>
```

`./mvnw package` creates the WAR file in the `target` folder. You can deploy it on any servlet container for Jakarta EE 11 (Servlet 6.1), for example a [Jetty 12.1](https://jetty.org/docs/jetty/12.1/operations-guide/) or [Tomcat 11](https://tomcat.apache.org/) installation. The service is then available under the context path of the application, for example `/cxf-jaxws-jetty-xml-config-0.0.1-SNAPSHOT/codenotfound/ws/helloworld`.

## Summary

You built a contract first web service as a WAR with a Spring XML configuration: `web.xml` starts the Spring context and the `CXFServlet`, `<jaxws:endpoint>` publishes the endpoint, and `<jaxws:client>` creates the client. You tested it on an embedded Jetty with the standard `Endpoint.publish()`, and deployed on Jetty with the Jetty Maven plugin.

Next: add an extra element to the SOAP header of a request, in the [Apache CXF SOAP Header Example](../cxf-jaxws-soap-header/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/cxf-jaxws/issues).
