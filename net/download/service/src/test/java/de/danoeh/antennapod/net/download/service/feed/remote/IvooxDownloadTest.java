package de.danoeh.antennapod.net.download.service.feed.remote;

import de.danoeh.antennapod.net.common.IvooxMedia;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.junit.Test;

import java.io.IOException;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.fail;

public class IvooxDownloadTest {
    private static final String ENCLOSURE = "https://www.ivoox.com/plantas-parasitas-simbiosis-animales-botanica"
            + "_mf_185457097_feed_1.mp3?d=1797721973";
    private static final String PREVIEW = "https://ivoox.mc.tritondigital.com/media/plantas_mo_185457097_1.mp3";
    private static final String WEB = "https://www.ivoox.com/listen_mn_185457097_1.mp3";
    private final Request enclosure = new Request.Builder().url(ENCLOSURE).build();

    @Test
    public void prefersLargerWebAudioForSameEpisode() throws IOException {
        Response preview = audio(PREVIEW, 200, "preview");
        Response full = audio(WEB, 200, "full episode");
        Response result = IvooxDownload.preferFullEpisode(enclosure, preview, request -> {
            assertEquals(WEB, request.url().toString());
            return full;
        });
        assertSame(full, result);
        assertEquals("full episode", result.body().string());
    }

    @Test
    public void keepsOriginalWhenWebDownloadIsUnavailableOrShorter() throws IOException {
        for (Response web : new Response[] {
                audio(WEB, 200, "clip"), audio(WEB, 403, "access denied"),
                audio(WEB, 200, "login required").newBuilder().header("Content-Type", "text/html").build()}) {
            Response original = audio(PREVIEW, 200, "original");
            assertSame(original, IvooxDownload.preferFullEpisode(enclosure, original, request -> web));
            assertEquals("original", original.body().string());
        }
        Response original = audio(PREVIEW, 200, "original");
        assertSame(original, IvooxDownload.preferFullEpisode(enclosure, original, request -> {
            throw new IOException();
        }));
    }

    @Test
    public void ignoresOtherHostsPrivateLinksAndUnrelatedRedirects() throws IOException {
        IvooxMedia.HttpCall unused = request -> {
            fail("Unexpected request to " + request.url());
            return null;
        };
        for (String url : new String[] {ENCLOSURE.replace("www.ivoox.com", "www.ivoox.com.example.org"),
                ENCLOSURE + "&token=private", ENCLOSURE.replace("185457097", "123")}) {
            Response preview = audio(PREVIEW, 200, "preview");
            Request request = new Request.Builder().url(url).build();
            assertSame(preview, IvooxDownload.preferFullEpisode(request, preview, unused));
        }
        Response direct = audio(ENCLOSURE, 200, "episode");
        assertSame(direct, IvooxDownload.preferFullEpisode(enclosure, direct, unused));
    }

    @Test
    public void restartsIfPartialFileCouldBelongToPreview() throws IOException {
        Request partial = enclosure.newBuilder().header("Range", "bytes=3-").header("If-Range", "tag").build();
        Response full = audio(WEB, 200, "full episode");
        Response result = IvooxDownload.preferFullEpisode(partial, audio(PREVIEW, 206, "view"), request -> {
            assertNull(request.header("Range"));
            assertNull(request.header("If-Range"));
            return request.url().toString().equals(ENCLOSURE) ? audio(PREVIEW, 200, "preview") : full;
        });
        assertSame(full, result);
    }

    @Test
    public void discardsRangeIfPreviewServerIgnoresIt() throws IOException {
        Request partial = enclosure.newBuilder().header("Range", "bytes=3-").header("If-Range", "tag").build();
        Response full = audio(WEB, 200, "full episode");
        Response result = IvooxDownload.preferFullEpisode(partial, audio(PREVIEW, 200, "preview"), request -> {
            assertEquals(WEB, request.url().toString());
            assertNull(request.header("Range"));
            assertNull(request.header("If-Range"));
            return full;
        });
        assertSame(full, result);
    }

    @Test
    public void resumesBeyondPreviewLength() throws IOException {
        Request partial = enclosure.newBuilder().header("Range", "bytes=20000000-").build();
        Response remaining = audio(WEB, 206, "remaining").newBuilder()
                .header("Content-Range", "bytes 20000000-20000008/20000009").build();
        Response result = IvooxDownload.preferFullEpisode(partial, audio(PREVIEW, 416, ""), request -> {
            assertEquals("bytes=20000000-", request.header("Range"));
            return remaining;
        });
        assertSame(remaining, result);
    }

    @Test
    public void usesPreviewRangeTotalWithoutDownloadingPreviewAgain() throws IOException {
        Request partial = enclosure.newBuilder().header("Range", "bytes=3-").header("If-Range", "tag").build();
        Response preview = audio(PREVIEW, 206, "view").newBuilder().header("Content-Range", "bytes 3-6/7").build();
        Response full = audio(WEB, 200, "full episode").newBuilder()
                .header("Content-Type", "audio/mpeg; charset=binary").build();
        Response result = IvooxDownload.preferFullEpisode(partial, preview, request -> {
            assertEquals(WEB, request.url().toString());
            assertNull(request.header("Range"));
            assertNull(request.header("If-Range"));
            return full;
        });
        assertSame(full, result);
    }

    @Test
    public void restartsOriginalIfWebAudioIsShorterThanWholePreview() throws IOException {
        Request partial = enclosure.newBuilder().header("Range", "bytes=3-").build();
        Response preview = audio(PREVIEW, 206, "view").newBuilder().header("Content-Range", "bytes 3-6/7").build();
        Response original = audio(PREVIEW, 200, "preview");
        Response result = IvooxDownload.preferFullEpisode(partial, preview, request -> {
            assertNull(request.header("Range"));
            return WEB.equals(request.url().toString()) ? audio(WEB, 200, "short") : original;
        });
        assertSame(original, result);
    }

    @Test
    public void rejectsWrongIncompleteOrMalformedRemainingRanges() throws IOException {
        Request partial = enclosure.newBuilder().header("Range", "bytes=20-").build();
        for (String range : new String[] {"bytes 2-4/5", "bytes 20-22/40", "bytes 20-24/25",
                "bytes 20-22/*", "bytes 20-22/99999999999999999999999999", "bytes 20-bad"}) {
            Response original = audio(PREVIEW, 416, "");
            Response remaining = audio(WEB, 206, "end").newBuilder().header("Content-Range", range).build();
            assertSame(original, IvooxDownload.preferFullEpisode(partial, original, request -> remaining));
        }
    }

    private static Response audio(String url, int code, String content) {
        return new Response.Builder().request(new Request.Builder().url(url).build()).protocol(Protocol.HTTP_1_1)
                .code(code).message("").header("Content-Type", "audio/mpeg")
                .body(ResponseBody.create(content, null)).build();
    }
}
