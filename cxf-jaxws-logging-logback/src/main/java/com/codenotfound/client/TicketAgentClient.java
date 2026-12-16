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
