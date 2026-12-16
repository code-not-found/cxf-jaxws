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
  void testWsdlDefinesExplicitHeader() {
    String wsdl = RestClient.create().get().uri(address + "?wsdl").retrieve().body(String.class);

    // the header is a part of the request message of the port type, and the binding sends it
    // in the SOAP header
    assertThat(wsdl)
        .contains("<wsdl:part element=\"xsTicketAgent:listFlightsRequestHeader\" name=\"header\">")
        .contains("<soap:header message=\"tns:listFlightsRequest\" part=\"header\"");
  }
}
