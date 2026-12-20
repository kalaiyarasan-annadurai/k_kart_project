package com.kkart.api_gateway;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.filter.OrderedGatewayFilter;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public class GatewayRequestControls implements GlobalFilter, Ordered {
    private static final Logger log = LoggerFactory.getLogger(GatewayRequestControls.class);
    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9._-]{1,64}");
    private static final int MAX_BUCKETS = 20_000;
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    @Override public int getOrder() { return Ordered.HIGHEST_PRECEDENCE; }

    @Override public Mono<Void> filter(ServerWebExchange exchange, org.springframework.cloud.gateway.filter.GatewayFilterChain chain) {
        var request = exchange.getRequest();
        String requestId = request.getHeaders().getFirst("X-Request-Id");
        if (requestId == null || !SAFE_ID.matcher(requestId).matches()) requestId = UUID.randomUUID().toString();
        final String id = requestId;
        exchange.getResponse().getHeaders().set("X-Request-Id", id);
        String path = request.getURI().getRawPath();
        Route matchedRoute = exchange.getAttribute(org.springframework.cloud.gateway.support.ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
        String route = matchedRoute == null ? "unmatched" : matchedRoute.getId();
        long started = System.nanoTime();
        if (!allow(clientIp(request), path)) {
            exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
            log.info("request_id={} method={} path={} route={} status=429 duration_ms=0", id, request.getMethod(), path, route);
            return exchange.getResponse().setComplete();
        }
        return chain.filter(exchange).doFinally(signal -> {
            int status = exchange.getResponse().getStatusCode() == null ? 200 : exchange.getResponse().getStatusCode().value();
            log.info("request_id={} method={} path={} route={} status={} duration_ms={}", id, request.getMethod(), path, route, status, Duration.ofNanos(System.nanoTime()-started).toMillis());
        });
    }

    static String clientIp(org.springframework.http.server.reactive.ServerHttpRequest request) {
        var remote = request.getRemoteAddress();
        if (remote == null) return "unknown";
        if (remote.getAddress() != null) return remote.getAddress().getHostAddress();
        String host = remote.getHostString();
        return host == null || host.isBlank() ? "unknown" : host;
    }

    boolean allow(String ip, String path) {
        boolean isAuth = path.matches("/api/(?:v1|users)/auth/(login|register)");
        boolean isOtpRequest = path.matches("/api/(?:v1|users)/auth/(?:register/)?otp/request");
        boolean isOtpVerify = path.matches("/api/(?:v1|users)/auth/(?:register/)?otp/verify");
        boolean isPhoneOtpRequest = path.equals("/api/v1/users/me/phone/otp/request");
        boolean isPhoneOtpVerify = path.equals("/api/v1/users/me/phone/otp/verify");
        int limit = (isAuth || isOtpRequest || isPhoneOtpRequest) ? 5
                : (isOtpVerify || isPhoneOtpVerify || path.startsWith("/api/v1/assistant/")) ? 10
                : Integer.MAX_VALUE;
        if (limit == Integer.MAX_VALUE) return true;
        long minute = System.currentTimeMillis() / 60_000;
        String bucketScope = isAuth ? "/api/auth/"
                : isOtpRequest ? "/api/auth/otp/request"
                : isOtpVerify ? "/api/auth/otp/verify"
                : isPhoneOtpRequest ? "/api/me/phone/otp/request"
                : isPhoneOtpVerify ? "/api/me/phone/otp/verify"
                : path.substring(0, path.lastIndexOf('/') + 1);
        String key = ip + ':' + bucketScope;
        if (buckets.size() >= MAX_BUCKETS && !buckets.containsKey(key)) {
            buckets.entrySet().removeIf(entry -> entry.getValue().minute < minute);
            if (buckets.size() >= MAX_BUCKETS) return false;
        }
        Bucket bucket = buckets.computeIfAbsent(key, ignored -> new Bucket(minute));
        synchronized (bucket) {
            if (bucket.minute != minute) { bucket.minute = minute; bucket.count.set(0); }
            return bucket.count.incrementAndGet() <= limit;
        }
    }

    private static final class Bucket { volatile long minute; final AtomicInteger count = new AtomicInteger(); Bucket(long minute) { this.minute = minute; } }
}
