package de.danoeh.antennapod.net.common;

import androidx.annotation.Nullable;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.Response;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class IvooxMedia {
    private static final Pattern PUBLIC_ENCLOSURE = Pattern.compile(
            "https://www\\.ivoox\\.com/[^/?#]*_mf_([0-9]+)_feed_1\\.mp3(?:\\?d=[0-9]+)?");

    private final String enclosure;
    private final String episodeId;

    private IvooxMedia(String enclosure, String episodeId) {
        this.enclosure = enclosure;
        this.episodeId = episodeId;
    }

    @Nullable
    public static IvooxMedia fromEnclosure(String url) {
        if (!url.startsWith("https://www.ivoox.com/")) {
            return null;
        }
        Matcher match = PUBLIC_ENCLOSURE.matcher(url);
        return match.matches() ? new IvooxMedia(url, match.group(1)) : null;
    }

    public String getWebUrl() {
        return "https://www.ivoox.com/listen_mn_" + episodeId + "_1.mp3";
    }

    public boolean isPreview(Response response) {
        return response.request().url().encodedPath().endsWith("_mo_" + episodeId + "_1.mp3");
    }

    public static boolean isMp3(Response response) {
        MediaType type = MediaType.parse(response.header("Content-Type", ""));
        return type != null && "audio".equals(type.type()) && "mpeg".equals(type.subtype());
    }

    public interface HttpCall {
        Response execute(Request request) throws IOException;
    }

    public String resolveStreamUrl() {
        return resolveStreamUrl(request -> AntennapodHttpClient.getHttpClient().newCall(request).execute());
    }

    String resolveStreamUrl(HttpCall client) {
        Request head = new Request.Builder().url(enclosure).header("Accept-Encoding", "identity").head().build();
        long length;
        try (Response original = client.execute(head)) {
            if (original.code() != HttpURLConnection.HTTP_OK || !isPreview(original)) {
                return enclosure;
            }
            length = Long.parseLong(original.header("Content-Length", "-1"));
            if (length <= 0) {
                return enclosure;
            }
        } catch (IOException | NumberFormatException e) {
            return enclosure;
        }

        String webUrl = getWebUrl();
        try (Response web = client.execute(head.newBuilder().url(webUrl).build())) {
            if (web.code() == HttpURLConnection.HTTP_OK && isMp3(web)
                    && Long.parseLong(web.header("Content-Length", "-1")) > length) {
                return webUrl;
            }
        } catch (IOException | NumberFormatException e) {
            return enclosure;
        }
        return enclosure;
    }
}
