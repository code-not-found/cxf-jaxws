# Apache CXF Digital Signature Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/cxf-jaxws-digital-signature/)._

This guide walks you through the process of signing the SOAP messages of an [Apache CXF](https://cxf.apache.org/) web service and client with WS-Security, using the WS-Security interceptors of CXF, which are based on [Apache WSS4J](https://ws.apache.org/wss4j/), and [Spring Boot](https://spring.io/projects/spring-boot) SSL bundles for the keys and certificates.

## What You Will Build

You will build a Spring Boot application with a Ticket Agent web service and a CXF client that sign every message they send, and check the signature of every message they receive. You will create the key stores and trust stores of both sides with `keytool`. The tests check that a signed call works, that the server rejects a request without a signature, and which algorithms the signature uses.

## What You Need

* About 12 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25. The JDK also provides `keytool`.
* Nothing else: the Maven wrapper downloads Maven for you, and Spring Boot starts an embedded Tomcat.

This tutorial builds on the [Apache CXF Spring Boot Example](../cxf-jaxws-spring-boot/README.md), which explains the `pom.xml`, the code generation from the WSDL, and the endpoint and client configuration. Only what is new is explained here.

> [!TIP]
> If you want to learn more about Apache CXF, head over to the [Apache CXF tutorials page](../README.md).

## What is a Digital Signature?

A digital signature proves who created a message, and that nobody changed it on the way. The sender calculates a digest (a hash) of the parts of the message it signs, and encrypts that digest with its private key. The receiver calculates the digest again, and checks it against the signature with the certificate of the sender, which holds the matching public key.

[WS-Security](https://docs.oasis-open.org/wss-m/wss/v1.1.1/os/wss-SOAPMessageSecurity-v1.1.1-os.html) defines how a signature goes into the `wsse:Security` header of a SOAP message. Unlike [HTTPS](../cxf-jaxws-https/README.md), which protects the connection, the signature stays with the message: it also protects it when it passes through other systems, and the receiver can keep it as proof.

Each side signs the messages it sends with its own private key, and checks the messages it receives with the certificate of the other side:

```mermaid
flowchart TD
    A[TicketAgentClient] -->|request signed with the client key| B[WSS4JInInterceptor of the endpoint]
    B -->|signature checked with the client certificate| C[TicketAgentImpl]
    C --> D[WSS4JOutInterceptor of the endpoint]
    D -->|response signed with the server key| E[WSS4JInInterceptor of the client]
    E -->|signature checked with the server certificate| A
```

The messages also get a time stamp, which is signed too. The receiver rejects a message whose time stamp has expired, so a message that someone recorded can't be sent again later.

## General Project Overview

Tools used:

* Apache CXF 4.2
* Apache WSS4J 4.0 (comes with Apache CXF)
* Spring Boot 4.2
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The web service is the Ticket Agent from the [W3C WSDL 1.1 specification](https://www.w3.org/TR/wsdl11elementidentifiers/#Iri-ref-ex), the same as in the [basic authentication example](../cxf-jaxws-basic-authentication/README.md). The `pom.xml` adds the WS-Security module of CXF, which brings WSS4J:

```xml
    <!-- the WS-Security interceptors, based on Apache WSS4J -->
    <dependency>
      <groupId>org.apache.cxf</groupId>
      <artifactId>cxf-rt-ws-security</artifactId>
      <version>${cxf.version}</version>
    </dependency>
```

A test also uses the logging interceptor of CXF, to look at the signed request:

```xml
    <!-- logs the signed request in a test -->
    <dependency>
      <groupId>org.apache.cxf</groupId>
      <artifactId>cxf-rt-features-logging</artifactId>
      <version>${cxf.version}</version>
      <scope>test</scope>
    </dependency>
```

The project has the following directory structure:

```text
cxf-jaxws-digital-signature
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
    │   │   ├── endpoint
    │   │   │   ├── EndpointConfig.java
    │   │   │   └── TicketAgentImpl.java
    │   │   └── security
    │   │       └── SignatureInterceptors.java
    │   └── resources
    │       ├── application.yml
    │       ├── ssl
    │       │   ├── client-keystore.p12
    │       │   ├── client-truststore.p12
    │       │   ├── server-keystore.p12
    │       │   └── server-truststore.p12
    │       └── wsdl
    │           └── ticketagent.wsdl
    └── test
        └── java/com/codenotfound
            └── SpringCxfApplicationTest.java
```

## Create the Key Stores and Trust Stores

Both sides need a key store with their own key pair, and a trust store with the certificate of the other side. Create them with `keytool`, in the standard PKCS12 format, in `src/main/resources/ssl`.

First, generate a key pair and a self-signed certificate for each side, and export the certificates:

<!-- readme-check: skip -->
```bash
keytool -genkeypair -alias server -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=server" \
  -keystore server-keystore.p12 -storetype PKCS12 -storepass server-keystore-p455w0rd
keytool -exportcert -alias server -keystore server-keystore.p12 \
  -storepass server-keystore-p455w0rd -rfc -file server.crt

keytool -genkeypair -alias client -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=client" \
  -keystore client-keystore.p12 -storetype PKCS12 -storepass client-keystore-p455w0rd
keytool -exportcert -alias client -keystore client-keystore.p12 \
  -storepass client-keystore-p455w0rd -rfc -file client.crt
```

Then import the certificate of each side in the trust store of the other side, and delete the exported files:

<!-- readme-check: skip -->
```bash
keytool -importcert -alias client -file client.crt -noprompt \
  -keystore server-truststore.p12 -storetype PKCS12 -storepass server-truststore-p455w0rd
keytool -importcert -alias server -file server.crt -noprompt \
  -keystore client-truststore.p12 -storetype PKCS12 -storepass client-truststore-p455w0rd
rm server.crt client.crt
```

> [!NOTE]
> Self-signed certificates are fine for a tutorial or a test. In production, the certificates are usually signed by a certificate authority (CA), and both sides trust that CA. The certificates in this example are valid until December 2036. To renew them, run the commands above again. The old version of this example used JKS stores, and a `.properties` file for each store to tell WSS4J where to find it.

## Configure the SSL Bundles

A Spring Boot [SSL bundle](https://docs.spring.io/spring-boot/reference/features/ssl.html) groups a key store and a trust store under a name. They are usually used for HTTPS, but here they only hold the keys and certificates for the signatures. The `application.yml` defines a bundle for each side:

```yaml
spring:
  ssl:
    # the SSL bundles only hold the keys and certificates: the messages are signed, not sent over TLS
    bundle:
      jks:
        server:
          # the private key and certificate the server signs its responses with
          key:
            alias: server
          keystore:
            location: classpath:ssl/server-keystore.p12
            password: server-keystore-p455w0rd
            type: PKCS12
          # the certificate the server checks the signature of the requests with
          truststore:
            location: classpath:ssl/server-truststore.p12
            password: server-truststore-p455w0rd
            type: PKCS12
        client:
          # the private key and certificate the client signs its requests with
          key:
            alias: client
          keystore:
            location: classpath:ssl/client-keystore.p12
            password: client-keystore-p455w0rd
            type: PKCS12
          # the certificate the client checks the signature of the responses with
          truststore:
            location: classpath:ssl/client-truststore.p12
            password: client-truststore-p455w0rd
            type: PKCS12
```

The `key.alias` names the key pair in the key store that the side signs with. The private keys have the same password as their key store: `keytool` does that for PKCS12 stores.

> [!CAUTION]
> Don't put real passwords in the `application.yml`. Pass them in as environment variables, or load them from a secret store.

## Create the WS-Security Interceptors

CXF adds WS-Security to a message with the `WSS4JOutInterceptor`, and checks it with the `WSS4JInInterceptor`. Both take a map with the [WSS4J configuration properties](https://ws.apache.org/wss4j/config.html). The client and the server use the same settings, with their own SSL bundle, so the class `SignatureInterceptors` creates the interceptors for both:

```java
/**
 * Creates the WS-Security interceptors that the client and the server both use.
 */
public final class SignatureInterceptors {

  // add a time stamp to the message and sign it
  private static final String ACTIONS = WSHandlerConstants.TIMESTAMP + " " + WSHandlerConstants.SIGNATURE;

  // the parts of the message to sign: the body and the time stamp
  private static final String SIGNATURE_PARTS =
      "{}{" + WSS4JConstants.URI_SOAP11_ENV + "}Body;{}{" + WSS4JConstants.WSU_NS + "}Timestamp";

  // the property under which the interceptors find the keys and certificates
  private static final String CRYPTO = "signatureCrypto";

  private SignatureInterceptors() {}

  /**
   * Adds a time stamp to the outgoing messages and signs them with the private key of the bundle.
   */
  public static WSS4JOutInterceptor signing(SslBundle sslBundle) {
    String keyPassword = sslBundle.getStores().getKeyStorePassword();
    // WSS4J asks a callback handler for the password of the private key
    CallbackHandler passwordCallbackHandler = callbacks -> {
      for (Callback callback : callbacks) {
        if (callback instanceof WSPasswordCallback passwordCallback) {
          passwordCallback.setPassword(keyPassword);
        }
      }
    };

    Map<String, Object> properties = new HashMap<>();
    properties.put(WSHandlerConstants.ACTION, ACTIONS);
    properties.put(WSHandlerConstants.USER, sslBundle.getKey().getAlias());
    properties.put(WSHandlerConstants.PW_CALLBACK_REF, passwordCallbackHandler);
    properties.put(WSHandlerConstants.SIG_PROP_REF_ID, CRYPTO);
    properties.put(CRYPTO, crypto(sslBundle));
    properties.put(WSHandlerConstants.SIGNATURE_PARTS, SIGNATURE_PARTS);
    // RSA with SHA-256 instead of the SHA-1 defaults of WSS4J
    properties.put(WSHandlerConstants.SIG_ALGO, WSS4JConstants.RSA_SHA256);
    properties.put(WSHandlerConstants.SIG_DIGEST_ALGO, WSS4JConstants.SHA256);

    return new WSS4JOutInterceptor(properties);
  }

  /**
   * Checks the time stamp and the signature of the incoming messages against the trust store of
   * the bundle.
   */
  public static WSS4JInInterceptor verifying(SslBundle sslBundle) {
    Map<String, Object> properties = new HashMap<>();
    properties.put(WSHandlerConstants.ACTION, ACTIONS);
    properties.put(WSHandlerConstants.SIG_VER_PROP_REF_ID, CRYPTO);
    properties.put(CRYPTO, crypto(sslBundle));

    return new WSS4JInInterceptor(properties);
  }

  // our own private key and certificate, and the certificate of the other side
  private static Merlin crypto(SslBundle sslBundle) {
    Merlin crypto = new Merlin();
    crypto.setKeyStore(sslBundle.getStores().getKeyStore());
    crypto.setTrustStore(sslBundle.getStores().getTrustStore());

    return crypto;
  }
}
```

The `WSS4JOutInterceptor` gets these properties:

* `ACTION`: what to add to the message, here a time stamp and a signature.
* `USER`: the alias of the key pair to sign with, the `key.alias` of the bundle.
* `PW_CALLBACK_REF`: a `CallbackHandler` that WSS4J asks for the password of the private key. The old version of this example had a class with an empty callback handler for this, and put the password in a `.properties` file.
* `SIG_PROP_REF_ID`: the name of the property that holds the `Crypto` object with the keys and certificates. The `Merlin` crypto of WSS4J gets the key store and the trust store of the SSL bundle, so no `.properties` files are needed.
* `SIGNATURE_PARTS`: the parts of the message to sign. By default, WSS4J signs only the SOAP body. Signing the time stamp too means that nobody can change it.
* `SIG_ALGO` and `SIG_DIGEST_ALGO`: RSA with SHA-256 for the signature, and SHA-256 for the digests. Without them, WSS4J uses SHA-1 for the digests and, for an RSA key, RSA with SHA-1 for the signature. SHA-1 is no longer considered secure.

The `WSS4JInInterceptor` checks that the incoming message has the same actions, a time stamp and a signature, and checks the signature with the certificates in the trust store, which it finds through `SIG_VER_PROP_REF_ID`.

## Add the Interceptors to the Endpoint and the Client

The endpoint checks the signature of the requests, and signs its responses. `EndpointConfig`:

```java
  @Bean
  public EndpointImpl ticketAgentEndpoint(Bus bus, SslBundles sslBundles) {
    SslBundle sslBundle = sslBundles.getBundle("server");

    EndpointImpl endpoint = new EndpointImpl(bus, new TicketAgentImpl());
    // check the signature of the requests
    endpoint.getInInterceptors().add(SignatureInterceptors.verifying(sslBundle));
    // sign the responses
    endpoint.getOutInterceptors().add(SignatureInterceptors.signing(sslBundle));
    endpoint.publish("/ticketagent");

    return endpoint;
  }
```

The client does the opposite: it signs its requests, and checks the signature of the responses. `ClientConfig`:

```java
  @Bean
  public TicketAgent ticketAgentProxy(SslBundles sslBundles,
      @Value("${app.ticketagent.address}") String address) {
    SslBundle sslBundle = sslBundles.getBundle("client");

    JaxWsProxyFactoryBean jaxWsProxyFactoryBean = new JaxWsProxyFactoryBean();
    jaxWsProxyFactoryBean.setServiceClass(TicketAgent.class);
    jaxWsProxyFactoryBean.setAddress(address);
    // sign the requests
    jaxWsProxyFactoryBean.getOutInterceptors().add(SignatureInterceptors.signing(sslBundle));
    // check the signature of the responses
    jaxWsProxyFactoryBean.getInInterceptors().add(SignatureInterceptors.verifying(sslBundle));

    return jaxWsProxyFactoryBean.create(TicketAgent.class);
  }
```

The code of the endpoint and the client doesn't change: the interceptors do all the work.

## The Signed Message

The `wsse:Security` header of a signed request looks like this (formatted, with shortened values):

<!-- readme-check: skip -->
```xml
<wsse:Security soap:mustUnderstand="1">
  <ds:Signature Id="SIG-91168287-...">
    <ds:SignedInfo>
      <ds:CanonicalizationMethod Algorithm="http://www.w3.org/2001/10/xml-exc-c14n#" />
      <ds:SignatureMethod Algorithm="http://www.w3.org/2001/04/xmldsig-more#rsa-sha256" />
      <!-- the body -->
      <ds:Reference URI="#id-7ba246b6-...">
        <ds:DigestMethod Algorithm="http://www.w3.org/2001/04/xmlenc#sha256" />
        <ds:DigestValue>h420h+zoxqkD...</ds:DigestValue>
      </ds:Reference>
      <!-- the time stamp -->
      <ds:Reference URI="#TS-a6556d18-...">
        <ds:DigestMethod Algorithm="http://www.w3.org/2001/04/xmlenc#sha256" />
        <ds:DigestValue>sB3zTy9e+QzP...</ds:DigestValue>
      </ds:Reference>
    </ds:SignedInfo>
    <ds:SignatureValue>ocpiSAhZ+JFv...</ds:SignatureValue>
    <!-- which certificate checks the signature: its issuer and serial number -->
    <ds:KeyInfo>
      <wsse:SecurityTokenReference>
        <ds:X509Data>
          <ds:X509IssuerSerial>
            <ds:X509IssuerName>CN=client</ds:X509IssuerName>
            <ds:X509SerialNumber>8000780775854226275</ds:X509SerialNumber>
          </ds:X509IssuerSerial>
        </ds:X509Data>
      </wsse:SecurityTokenReference>
    </ds:KeyInfo>
  </ds:Signature>
  <wsu:Timestamp wsu:Id="TS-a6556d18-...">
    <wsu:Created>2026-12-16T04:29:27.767Z</wsu:Created>
    <wsu:Expires>2026-12-16T04:34:27.767Z</wsu:Expires>
  </wsu:Timestamp>
</wsse:Security>
```

* The signature has a reference to each signed part, with its digest: the body (`id-...`) and the time stamp (`TS-...`).
* The `KeyInfo` doesn't contain the certificate itself, only its issuer and serial number: the receiver looks the certificate up in its trust store.
* The time stamp expires 5 minutes after it was created.
* `soap:mustUnderstand="1"` tells the receiver that it must process the header: a receiver without WS-Security rejects the message instead of ignoring the signature.

## Test the Signatures

`SpringCxfApplicationTest` starts the complete application on a free port, like in the [Spring Boot example](../cxf-jaxws-spring-boot/README.md). `testListFlights()` checks that the client receives flight 101: the server accepted the signature of the request, and the client the signature of the response.

`testListFlightsWithoutSignature()` calls the endpoint with a proxy without the WS-Security interceptors. The server rejects the request with a SOAP fault, which doesn't say why. The log of the server does, and `OutputCaptureExtension` captures it:

```java
  @Test
  void testListFlightsWithoutSignature(CapturedOutput output) {
    // a proxy without the WS-Security interceptors: it sends the request without a signature
    JaxWsProxyFactoryBean jaxWsProxyFactoryBean = new JaxWsProxyFactoryBean();
    jaxWsProxyFactoryBean.setAddress("http://localhost:" + PORT + "/codenotfound/ws/ticketagent");
    TicketAgent unsignedProxy = jaxWsProxyFactoryBean.create(TicketAgent.class);

    assertThatThrownBy(() -> unsignedProxy.listFlights(new TListFlights()))
        .isInstanceOf(SOAPFaultException.class)
        .hasMessage("A security error was encountered when verifying the message");

    // the fault doesn't tell the client why, the log of the server does: the request doesn't have
    // the time stamp and signature that the server expects
    assertThat(output).contains("Security processing failed (actions mismatch)");
  }
```

CXF logs every failed call as a warning, with the stack trace. The test class raises the level of that logger (`org.apache.cxf.phase.PhaseInterceptorChain`) to `ERROR`, to keep the output readable.

`testRequestIsSigned()` adds the `LoggingOutInterceptor` of CXF to the client proxy for one call. It logs the request after the WS-Security interceptor signed it, so the test can check which parts are signed, with which algorithms:

```java
  @Test
  void testRequestIsSigned(CapturedOutput output) {
    // log the requests of the client, after the WS-Security interceptor signed them
    Client client = ClientProxy.getClient(ticketAgentProxy);
    LoggingOutInterceptor loggingOutInterceptor = new LoggingOutInterceptor();
    client.getOutInterceptors().add(loggingOutInterceptor);
    try {
      ticketAgentClient.listFlights();
    } finally {
      client.getOutInterceptors().remove(loggingOutInterceptor);
    }

    // the client signed the body and the time stamp, with RSA and SHA-256
    assertThat(output).contains(
        "<ds:SignatureMethod Algorithm=\"http://www.w3.org/2001/04/xmldsig-more#rsa-sha256\"/>",
        "<ds:DigestMethod Algorithm=\"http://www.w3.org/2001/04/xmlenc#sha256\"/>",
        "<ds:Reference URI=\"#id-", "<ds:Reference URI=\"#TS-");
  }
```

Open a command prompt in the project root folder and run the tests (on Windows, use `mvnw` instead of `./mvnw`):

```bash
./mvnw verify
```

The result is a successful build. The warning is the server rejecting the unsigned request:

```text
2026-12-16T05:31:22.599+01:00  INFO 12836 --- [           main] o.a.cxf.services.TicketAgent.REQ_OUT     : REQ_OUT
2026-12-16T05:31:23.185+01:00  INFO 12836 --- [           main] c.codenotfound.client.TicketAgentClient  : Client received flights=[101]
2026-12-16T05:31:23.252+01:00  WARN 12836 --- [io-11271-exec-2] o.a.c.w.s.wss4j.WSS4JInInterceptor       : Security processing failed (actions mismatch)
2026-12-16T05:31:23.296+01:00  INFO 12836 --- [           main] c.codenotfound.client.TicketAgentClient  : Client received flights=[101]
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 4.335 s -- in com.codenotfound.SpringCxfApplicationTest
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

(The `REQ_OUT` line is followed by the signed request of `testRequestIsSigned()`, left out here.)

## Summary

You signed the SOAP messages of a CXF web service and client with WS-Security: the WSS4J interceptors of CXF add a signed time stamp and an RSA-SHA256 signature to every message, and check them on the other side, with the keys and certificates of a Spring Boot SSL bundle.

This is the last tutorial of the learning path. Head back to the [Apache CXF tutorials page](../README.md) for an overview of all examples.

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/cxf-jaxws/issues).
