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

    // the SOAP header: a part of the request message, like the body
    TListFlightsHeader header = new TListFlightsHeader();
    header.setClientId(clientId);

    LOGGER.info("Client sending clientId='{}'", clientId);
    TFlightsResponse response = ticketAgentProxy.listFlights(header, request);

    LOGGER.info("Client received flightNumbers={}", response.getFlightNumber());
    return response.getFlightNumber();
  }
}
