package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigInteger;

import javax.net.ssl.SSLHandshakeException;

import jakarta.xml.ws.WebServiceException;

import org.apache.cxf.jaxws.JaxWsProxyFactoryBean;
import org.example.ticketagent.TListFlights;
import org.example.ticketagent_wsdl11.TicketAgent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.TestSocketUtils;

import com.codenotfound.client.TicketAgentClient;

// CXF logs every failed call, with its stack trace, as a warning: hide it to keep the output of
// testListFlightsWithoutTrustStore() readable
@SpringBootTest(webEnvironment = WebEnvironment.DEFINED_PORT,
    properties = "logging.level.org.apache.cxf.phase.PhaseInterceptorChain=ERROR")
class SpringCxfApplicationTest {

  // a free port instead of 8443, so the test also runs when something else uses port 8443
  private static final int PORT = TestSocketUtils.findAvailableTcpPort();

  @DynamicPropertySource
  static void serverPort(DynamicPropertyRegistry registry) {
    registry.add("server.port", () -> PORT);
  }

  @Autowired
  private TicketAgentClient ticketAgentClient;

  @Test
  void testListFlights() {
    assertThat(ticketAgentClient.listFlights()).containsExactly(BigInteger.valueOf(101));
  }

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
}
