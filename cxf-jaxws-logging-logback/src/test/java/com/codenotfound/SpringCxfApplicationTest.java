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
