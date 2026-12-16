package com.codenotfound.security;

import java.util.HashMap;
import java.util.Map;

import javax.security.auth.callback.Callback;
import javax.security.auth.callback.CallbackHandler;

import org.apache.cxf.ws.security.wss4j.WSS4JInInterceptor;
import org.apache.cxf.ws.security.wss4j.WSS4JOutInterceptor;
import org.apache.wss4j.common.WSS4JConstants;
import org.apache.wss4j.common.crypto.Merlin;
import org.apache.wss4j.common.ext.WSPasswordCallback;
import org.apache.wss4j.dom.handler.WSHandlerConstants;
import org.springframework.boot.ssl.SslBundle;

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
