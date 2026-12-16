package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigInteger;

import jakarta.xml.ws.soap.SOAPFaultException;

import org.apache.cxf.endpoint.Client;
import org.apache.cxf.ext.logging.LoggingOutInterceptor;
import org.apache.cxf.frontend.ClientProxy;
import org.apache.cxf.jaxws.JaxWsProxyFactoryBean;
import org.example.ticketagent.TListFlights;
import org.example.ticketagent_wsdl11.TicketAgent;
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

// org.apache.cxf.services: the logger of the LoggingOutInterceptor; PhaseInterceptorChain: CXF logs
// every failed call, with its stack trace, as a warning
@SpringBootTest(webEnvironment = WebEnvironment.DEFINED_PORT,
    properties = {"logging.level.org.apache.cxf.services=INFO",
        "logging.level.org.apache.cxf.phase.PhaseInterceptorChain=ERROR"})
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

  @Autowired
  private TicketAgent ticketAgentProxy;

  @Test
  void testListFlights() {
    assertThat(ticketAgentClient.listFlights()).containsExactly(BigInteger.valueOf(101));
  }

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
}
