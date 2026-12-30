package de.danoeh.antennapod.net.common;

import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import org.junit.Test;

import java.io.IOException;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class IvooxMediaTest {
    private static final String RSS = "https://www.ivoox.com/plantas_mf_185457097_feed_1.mp3?d=1797721973";
    private static final String PREVIEW = "https://ivoox.mc.tritondigital.com/media/plantas_mo_185457097_1.mp3";
    private static final String WEB = "https://www.ivoox.com/listen_mn_185457097_1.mp3";

    @Test
    public void selectsPublicStreamUsingOnlyHeaders() {
        String stream = IvooxMedia.fromEnclosure(RSS).resolveStreamUrl(request -> {
            assertEquals("HEAD", request.method());
            assertEquals("identity", request.header("Accept-Encoding"));
            if (RSS.equals(request.url().toString())) {
                return preview();
            }
            assertEquals(WEB, request.url().toString());
            return headers("https://audio.ivoox.com/episode.mp3?expires=123", 200, "audio/mpeg", "104566326");
        });
        assertEquals(WEB, stream);
    }

    @Test
    public void fallsBackWhenFullAudioCannotBeVerified() {
        for (Response web : new Response[] {
                headers(WEB, 200, "audio/mpeg", "100"),
                headers(WEB, 200, "audio/mpeg", "unknown"),
                headers(WEB, 200, "text/html", "104566326"),
                headers(WEB, 403, "audio/mpeg", "104566326")}) {
            assertEquals(RSS, IvooxMedia.fromEnclosure(RSS).resolveStreamUrl(request ->
                    RSS.equals(request.url().toString()) ? preview() : web));
        }
        assertEquals(RSS, IvooxMedia.fromEnclosure(RSS).resolveStreamUrl(request -> {
            if (RSS.equals(request.url().toString())) {
                return preview();
            }
            throw new IOException();
        }));
    }

    @Test
    public void ignoresPrivateUrlsOtherHostsAndUnrelatedRedirects() {
        for (String url : new String[] {RSS + "&token=private", RSS.replace("www.ivoox.com", "example.com")}) {
            assertNull(IvooxMedia.fromEnclosure(url));
        }
        assertEquals(RSS, IvooxMedia.fromEnclosure(RSS).resolveStreamUrl(request -> {
            assertEquals(RSS, request.url().toString());
            return headers(PREVIEW.replace("185457097", "123"), 200, "audio/mpeg", "100");
        }));
    }

    @Test
    public void acceptsMp3WithContentTypeParameters() {
        assertEquals(WEB, IvooxMedia.fromEnclosure(RSS).resolveStreamUrl(request ->
                RSS.equals(request.url().toString()) ? preview()
                        : headers(WEB, 200, "Audio/MPEG; charset=binary", "104566326")));
    }

    @Test
    public void skipsWebRequestIfPreviewLengthIsUnavailable() {
        for (String length : new String[] {"0", "-1", "unknown"}) {
            assertEquals(RSS, IvooxMedia.fromEnclosure(RSS).resolveStreamUrl(request -> {
                assertEquals(RSS, request.url().toString());
                return headers(PREVIEW, 200, "audio/mpeg", length);
            }));
        }
    }

    private static Response preview() {
        return headers(PREVIEW, 200, "audio/mpeg", "11798195");
    }

    private static Response headers(String url, int status, String type, String length) {
        return new Response.Builder().request(new Request.Builder().url(url).head().build())
                .protocol(Protocol.HTTP_1_1).code(status).message("")
                .header("Content-Type", type).header("Content-Length", length).build();
    }
}
