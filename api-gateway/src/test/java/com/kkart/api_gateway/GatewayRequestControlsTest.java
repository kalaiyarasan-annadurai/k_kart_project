package com.kkart.api_gateway;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
class GatewayRequestControlsTest {
 @Test void loginIsLimitedToFiveRequestsPerMinutePerIp() { var filter=new GatewayRequestControls(); for(int i=0;i<5;i++) assertTrue(filter.allow("192.0.2.1","/api/v1/auth/login")); assertFalse(filter.allow("192.0.2.1","/api/v1/auth/login")); assertTrue(filter.allow("192.0.2.2","/api/v1/auth/login")); }
 @Test void assistantIsLimitedToTenAndCatalogIsNotThrottled() { var filter=new GatewayRequestControls(); for(int i=0;i<10;i++) assertTrue(filter.allow("192.0.2.3","/api/v1/assistant/chat")); assertFalse(filter.allow("192.0.2.3","/api/v1/assistant/chat")); assertTrue(filter.allow("192.0.2.3","/api/v1/products")); }
}
