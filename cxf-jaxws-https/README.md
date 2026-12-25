# Apache CXF HTTPS Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/cxf-jaxws-https/)._

This guide walks you through the process of exposing an [Apache CXF](https://cxf.apache.org/) web service over HTTPS with [Spring Boot](https://spring.io/projects/spring-boot), and of calling it from a CXF client that trusts the certificate of the server. Both sides get their keys and certificates from Spring Boot SSL bundles.

## What You Will Build

You will build a Spring Boot application with a Ticket Agent web service that only accepts HTTPS, and a CXF client that calls it over HTTPS. You will create the key store of the server and the trust store of the client with `keytool`. The tests call the service with the trust store, and without it.

## What You Need

* About 8 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25. The JDK also provides `keytool`.
* Nothing else: the Maven wrapper downloads Maven for you, and Spring Boot starts an embedded Tomcat.

This tutorial builds on the [Apache CXF Spring Boot Example](../cxf-jaxws-spring-boot/README.md), which explains the `pom.xml`, the code generation from the WSDL, and the endpoint and client configuration. Only what is new is explained here.

> [!TIP]
> If you want to learn more about Apache CXF, head over to the [Apache CXF tutorials page](../README.md).

## What is HTTPS?

[HTTPS](https://en.wikipedia.org/wiki/HTTPS) is HTTP over a connection that is encrypted with [Transport Layer Security](https://en.wikipedia.org/wiki/Transport_Layer_Security) (TLS). It gives you two things:

* **Authentication of the server**: the server proves its identity with a certificate, and the client checks that it trusts this certificate.
* **Encryption**: nobody between the client and the server can read or change the messages, including the password of the [Apache CXF Basic Authentication Example](../cxf-jaxws-basic-authentication/README.md).

The server needs a key store with its private key and certificate. The client needs a trust store with the certificates it trusts:

```mermaid
flowchart TD
    A[TicketAgentClient] -->|TLS handshake| B[Tomcat]
    B -->|certificate from server-keystore.p12| A
    A -->|checks it against client-truststore.p12| C{trusted?}
    C -->|yes| D[encrypted SOAP messages to TicketAgentImpl]
    C -->|no| E[SSLHandshakeException]
```

## General Project Overview

Tools used:

* Apache CXF 4.2
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The web service is the Ticket Agent from the [W3C WSDL 1.1 specification](https://www.w3.org/TR/wsdl11elementidentifiers/#Iri-ref-ex), the same as in the [basic authentication example](../cxf-jaxws-basic-authentication/README.md), with an `https` address in `src/main/resources/wsdl/ticketagent.wsdl`. The `pom.xml` needs nothing new: HTTPS support comes with Tomcat, Spring Boot and CXF.

The project has the following directory structure:

```text
cxf-jaxws-https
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
    │       ├── ssl
    │       │   ├── client-truststore.p12
    │       │   ├── server-keystore.p12
    │       │   └── server.crt
    │       └── wsdl
    │           └── ticketagent.wsdl
    └── test
        └── java/com/codenotfound
            └── SpringCxfApplicationTest.java
```

## Create the Key Store and Trust Store

Create the key store and trust store with `keytool`, in the standard PKCS12 format, in `src/main/resources/ssl`.

First, generate a key pair and a self-signed certificate for the server, in `server-keystore.p12`. The client checks that the host name in the address it calls matches the certificate, so the certificate contains `localhost` and `127.0.0.1` as subject alternative names (SAN):

<!-- readme-check: skip -->
```bash
keytool -genkeypair -alias server -keyalg RSA -keysize 2048 -validity 3650 \
  -dname "CN=localhost" -ext "SAN=dns:localhost,ip:127.0.0.1" \
  -keystore server-keystore.p12 -storetype PKCS12 -storepass server-keystore-p455w0rd
```

Then export the certificate of the server to `server.crt`, and import it in the trust store of the client, `client-truststore.p12`:

<!-- readme-check: skip -->
```bash
keytool -exportcert -alias server -keystore server-keystore.p12 \
  -storepass server-keystore-p455w0rd -rfc -file server.crt
keytool -importcert -alias server -file server.crt -noprompt \
  -keystore client-truststore.p12 -storetype PKCS12 -storepass client-truststore-p455w0rd
```

> [!NOTE]
> A self-signed certificate is fine for a tutorial or a test. In production, the server uses a certificate that is signed by a certificate authority (CA), and the client trusts that CA. The certificate in this example is valid until December 2036. To renew it, run the commands above again. The old version of this example used JKS stores, with a certificate for `CN=server` that doesn't match the `localhost` address of the service.

## Configure the SSL Bundles

A Spring Boot [SSL bundle](https://docs.spring.io/spring-boot/reference/features/ssl.html) groups the key store and trust store settings under a name. The `application.yml` defines two bundles, one for each side:

```yaml
spring:
  ssl:
    bundle:
      jks:
        # the key store of the server, which holds its private key and certificate
        server:
          keystore:
            location: classpath:ssl/server-keystore.p12
            password: server-keystore-p455w0rd
            type: PKCS12
        # the trust store of the client, which holds the certificate of the server
        client:
          truststore:
            location: classpath:ssl/client-truststore.p12
            password: client-truststore-p455w0rd
            type: PKCS12
```

> [!CAUTION]
> Don't put real passwords in the `application.yml`. Pass them in as environment variables, or load them from a secret store.

## Set Up HTTPS on the Server

The `server.ssl.bundle` property tells the embedded Tomcat to use the `server` bundle. Tomcat then only accepts HTTPS on the server port. The example uses port `8443`, the usual port for HTTPS in development:

```yaml
server:
  port: 8443
  ssl:
    # the SSL bundle with the private key and certificate of the server
    bundle: server
```

That's all for the server: the `CXFServlet` runs in Tomcat, so the endpoint itself doesn't change.

## Set Up HTTPS on the Client

The client calls the `https` address of the service, and uses the `client` bundle:

```yaml
app:
  ticketagent:
    # address of the Ticket Agent web service, used by the client
    address: https://localhost:${server.port}/codenotfound/ws/ticketagent
    # the SSL bundle the client uses to check the certificate of the server
    ssl-bundle: client
```

A CXF client sends its messages through an `HTTPConduit`, the HTTP transport of CXF. Its `TLSClientParameters` hold the TLS settings for the connections it opens. `ClientConfig` gets the bundle from the `SslBundles` bean of Spring Boot, and passes the `SSLContext` that the bundle creates to the conduit of the proxy:

```java
  @Bean
  public TicketAgent ticketAgentProxy(SslBundles sslBundles,
      @Value("${app.ticketagent.address}") String address,
      @Value("${app.ticketagent.ssl-bundle}") String sslBundle) {
    JaxWsProxyFactoryBean jaxWsProxyFactoryBean = new JaxWsProxyFactoryBean();
    jaxWsProxyFactoryBean.setServiceClass(TicketAgent.class);
    jaxWsProxyFactoryBean.setAddress(address);
    TicketAgent ticketAgentProxy = jaxWsProxyFactoryBean.create(TicketAgent.class);

    // trust the certificates in the trust store of the SSL bundle
    TLSClientParameters tlsClientParameters = new TLSClientParameters();
    tlsClientParameters.setSslContext(sslBundles.getBundle(sslBundle).createSslContext());

    // the HTTP transport of the proxy uses these TLS settings for every connection
    HTTPConduit httpConduit = (HTTPConduit) ClientProxy.getClient(ticketAgentProxy).getConduit();
    httpConduit.setTlsClientParameters(tlsClientParameters);

    return ticketAgentProxy;
  }
```

As the certificate contains the right host name, there is no need to turn off the host name check, like the old version of this example had to do with `setDisableCNCheck(true)`. The old version also limited the cipher suites. The defaults of a current JDK (TLS 1.3 and 1.2, with strong cipher suites) are a better choice.

> [!TIP]
> The CXF Spring Boot starter can also set the `TLSClientParameters` from an SSL bundle with properties, for every client that is created on the CXF bus of Spring Boot (`jaxWsProxyFactoryBean.setBus(bus)`): `cxf.client.ssl.enabled: true` and `cxf.client.ssl.default-bundle: client`. These properties are not in the CXF documentation yet, so this example sets the TLS parameters itself.

## Test the Web Service over HTTPS

`SpringCxfApplicationTest` starts the complete application on a free port, like in the [Spring Boot example](../cxf-jaxws-spring-boot/README.md), and contains two test cases:

* `testListFlights()` calls the endpoint with our client, which receives flight 101 over HTTPS.
* `testListFlightsWithoutTrustStore()` calls the endpoint with a proxy without TLS settings, which only trusts the certificate authorities of the JDK. It doesn't trust our self-signed certificate, so the TLS handshake fails:

```java
  @Test
  void testListFlightsWithoutTrustStore() {
    // a proxy without TLS settings: it only trusts the certificate authorities of the JDK
    JaxWsProxyFactoryBean jaxWsProxyFactoryBean = new JaxWsProxyFactoryBean();
    jaxWsProxyFactoryBean.setAddress("https://localhost:" + PORT + "/codenotfound/ws/ticketagent");
    TicketAgent ticketAgentProxy = jaxWsProxyFactoryBean.create(TicketAgent.class);

    assertThatThrownBy(() -> ticketAgentProxy.listFlights(new TListFlights()))
        .isInstanceOf(WebServiceException.class).cause()
        .isInstanceOf(SSLHandshakeException.class);
  }
```

The message of the `SSLHandshakeException` is the well-known `PKIX path building failed`: the client can't build a chain from the certificate of the server to a certificate it trusts. CXF also logs every failed call as a warning, with the stack trace, so the test raises the level of that logger (`org.apache.cxf.phase.PhaseInterceptorChain`) to `ERROR`.

Open a command prompt in the project root folder and run the tests (on Windows, use `mvnw` instead of `./mvnw`):

```bash
./mvnw verify
```

The result is a successful build:

```text
2026-12-16T05:24:28.299+01:00  INFO 16116 --- [           main] c.codenotfound.client.TicketAgentClient  : Client received flights=[101]
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.853 s -- in com.codenotfound.SpringCxfApplicationTest
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

## Try It Out

Start the application with `./mvnw spring-boot:run`, and call the endpoint with `curl`. Like any client, `curl` has to trust the certificate of the server: pass it with `--cacert`.

```bash
curl --cacert src/main/resources/ssl/server.crt -H "Content-Type: text/xml" -d '<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:tic="http://example.org/TicketAgent.xsd"><soapenv:Body><tic:listFlightsRequest><travelDate>2026-12-24</travelDate><startCity>LAX</startCity><endCity>SFO</endCity></tic:listFlightsRequest></soapenv:Body></soapenv:Envelope>' https://localhost:8443/codenotfound/ws/ticketagent
```

The endpoint answers with flight 101:

```text
<soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/"><soap:Body><ns2:listFlightsResponse xmlns:ns2="http://example.org/TicketAgent.xsd"><flightNumber>101</flightNumber></ns2:listFlightsResponse></soap:Body></soap:Envelope>
```

Without `--cacert`, `curl` refuses to connect, because it doesn't trust the certificate. And a request to `http://localhost:8443` gets a `400 Bad Request`: the port only accepts HTTPS.

## Summary

You exposed a CXF web service over HTTPS and called it from a CXF client: Tomcat gets its key and certificate from one SSL bundle, and the `TLSClientParameters` of the client conduit get the trusted certificate from another.

Next: sign the SOAP messages themselves with WS-Security, in the [Apache CXF Digital Signature Example](../cxf-jaxws-digital-signature/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/cxf-jaxws/issues).
