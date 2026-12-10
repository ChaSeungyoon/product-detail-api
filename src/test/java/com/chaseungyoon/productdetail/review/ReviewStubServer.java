package com.chaseungyoon.productdetail.review;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * 리뷰 클라이언트 테스트용 가짜 리뷰 HTTP 서버 (JDK 내장 {@link HttpServer}, 추가 의존성 없음).
 *
 * <p>실제 HTTP로 응답하므로 지연·실패가 진짜로 일어난다. 테스트 도중 응답 방식(정상·지연·상태 코드)을 바꿀 수 있고,
 * 받은 요청 수를 센다. "서킷이 열리면 리뷰 서비스를 아예 호출하지 않는다"를 요청 수로 확인하기 위해서다.</p>
 *
 * <p>정상 응답 본문은 상품 ID와 관계없이 평점 4.5, 리뷰 128개로 고정한다.</p>
 */
class ReviewStubServer {

	static final String OK_BODY = """
			{"productId":1001,"averageRating":4.5,"reviewCount":128}
			""";

	private final HttpServer server;
	private final ExecutorService executor;
	private final AtomicInteger requestCount = new AtomicInteger();

	private volatile int status = 200;
	private volatile Duration delay = Duration.ZERO;

	private ReviewStubServer(HttpServer server, ExecutorService executor) {
		this.server = server;
		this.executor = executor;
	}

	/** 빈 포트에서 서버를 띄운다. 지연 중인 요청이 다른 요청을 막지 않도록 요청마다 스레드를 쓴다. */
	static ReviewStubServer start() {
		try {
			HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
			ExecutorService executor = Executors.newCachedThreadPool();
			ReviewStubServer stub = new ReviewStubServer(server, executor);
			server.createContext("/", stub::handle);
			server.setExecutor(executor);
			server.start();
			return stub;
		}
		catch (IOException ex) {
			throw new IllegalStateException("테스트용 리뷰 서버를 띄울 수 없습니다.", ex);
		}
	}

	String baseUrl() {
		return "http://localhost:" + server.getAddress().getPort();
	}

	int requestCount() {
		return requestCount.get();
	}

	/** 요청 수를 0으로 되돌리고 즉시 정상 응답하도록 바꾼다. */
	void reset() {
		requestCount.set(0);
		respondOk();
	}

	void respondOk() {
		this.delay = Duration.ZERO;
		this.status = 200;
	}

	/** 정해진 시간만큼 기다린 뒤 정상 응답한다. */
	void respondOkAfter(Duration delay) {
		this.status = 200;
		this.delay = delay;
	}

	/** 즉시 주어진 상태 코드로 응답한다. */
	void respondWithStatus(int status) {
		this.delay = Duration.ZERO;
		this.status = status;
	}

	void stop() {
		server.stop(0);
		executor.shutdownNow();
	}

	private void handle(HttpExchange exchange) throws IOException {
		requestCount.incrementAndGet();
		try (exchange) {
			if (!delay.isZero()) {
				try {
					Thread.sleep(delay.toMillis());
				}
				catch (InterruptedException ex) {
					Thread.currentThread().interrupt();
					return;
				}
			}
			byte[] body = (status == 200 ? OK_BODY : "{\"code\":\"STUB_ERROR\",\"message\":\"stub\"}")
					.getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.sendResponseHeaders(status, body.length);
			try (OutputStream out = exchange.getResponseBody()) {
				out.write(body);
			}
		}
	}

}
