package com.kkart.api_gateway;
import static org.junit.jupiter.api.Assertions.*;
import java.net.InetSocketAddress;
import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;

class GatewayRequestControlsTest {
 @Test void loginIsLimitedToFiveRequestsPerMinutePerIp() { var filter=new GatewayRequestControls(); for(int i=0;i<5;i++) assertTrue(filter.allow("192.0.2.1","/api/v1/auth/login")); assertFalse(filter.allow("192.0.2.1","/api/v1/auth/login")); assertFalse(filter.allow("192.0.2.1","/api/users/auth/login")); assertTrue(filter.allow("192.0.2.2","/api/users/auth/register")); }
 @Test void assistantIsLimitedToTenAndCatalogIsNotThrottled() { var filter=new GatewayRequestControls(); for(int i=0;i<10;i++) assertTrue(filter.allow("192.0.2.3","/api/v1/assistant/chat")); assertFalse(filter.allow("192.0.2.3","/api/v1/assistant/chat")); assertTrue(filter.allow("192.0.2.3","/api/v1/products")); }
 @Test void otpEndpointsAreRateLimitedSeparately() {
  var filter = new GatewayRequestControls();
  for (int i = 0; i < 5; i++) assertTrue(filter.allow("192.0.2.9", "/api/v1/auth/otp/request"));
  assertFalse(filter.allow("192.0.2.9", "/api/v1/auth/otp/request"));
  assertFalse(filter.allow("192.0.2.9", "/api/v1/auth/register/otp/request"));
  for (int i = 0; i < 10; i++) assertTrue(filter.allow("192.0.2.9", "/api/v1/auth/otp/verify"));
  assertFalse(filter.allow("192.0.2.9", "/api/v1/auth/otp/verify"));
  assertFalse(filter.allow("192.0.2.9", "/api/v1/auth/register/otp/verify"));
 }
 @Test void unresolvedForwardedRemoteAddressExtractsHostStringSafely() {
  var req = MockServerHttpRequest.get("/api/v1/products").remoteAddress(InetSocketAddress.createUnresolved("203.0.113.10", 0)).build();
  assertEquals("203.0.113.10", GatewayRequestControls.clientIp(req));
 }
}
