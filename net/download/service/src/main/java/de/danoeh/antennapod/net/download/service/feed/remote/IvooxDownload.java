package de.danoeh.antennapod.net.download.service.feed.remote;

import androidx.annotation.Nullable;
import de.danoeh.antennapod.net.common.IvooxMedia;
import okhttp3.Request;
import okhttp3.Response;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class IvooxDownload {
    private static final Pattern CONTENT_RANGE = Pattern.compile("bytes ([0-9]+)-([0-9]+)/([0-9]+)");

    private IvooxDownload() {
    }

    static Response preferFullEpisode(Request enclosure, Response original, IvooxMedia.HttpCall client)
            throws IOException {
        IvooxMedia media = IvooxMedia.fromEnclosure(enclosure.url().toString());
        if (media == null || !media.isPreview(original)) {
            return original;
        }

        if (original.code() == HttpURLConnection.HTTP_PARTIAL) {
            long total = rangeTotal(original, enclosure.header("Range"));
            original.close();
            enclosure = withoutRange(enclosure);
            if (total > 0) {
                Response full = tryWebAudio(enclosure, media, total, client);
                return full != null ? full : client.execute(enclosure);
            }
            original = client.execute(enclosure);
        }
        long length = original.body().contentLength();
        if (original.code() == HttpURLConnection.HTTP_OK) {
            if (length <= 0) {
                return original;
            }
            if (enclosure.header("Range") != null) {
                enclosure = withoutRange(enclosure);
            }
        } else if (original.code() != 416 || enclosure.header("Range") == null) {
            return original;
        }

        Response full = tryWebAudio(enclosure, media, length, client);
        if (full == null) {
            return original;
        }
        original.close();
        return full;
    }

    private static Request withoutRange(Request request) {
        return request.newBuilder().removeHeader("Range").removeHeader("If-Range").build();
    }

    @Nullable
    private static Response tryWebAudio(Request enclosure, IvooxMedia media, long previewLength,
                                        IvooxMedia.HttpCall client) {
        Request webRequest = enclosure.newBuilder().url(media.getWebUrl()).build();
        Response web;
        try {
            web = client.execute(webRequest);
        } catch (IOException e) {
            return null;
        }
        String range = enclosure.header("Range");
        boolean valid = range == null
                ? web.code() == HttpURLConnection.HTTP_OK && web.body().contentLength() > previewLength
                : web.code() == HttpURLConnection.HTTP_PARTIAL && rangeTotal(web, range) > 0;
        if (valid && IvooxMedia.isMp3(web)) {
            return web;
        }
        web.close();
        return null;
    }

    private static long rangeTotal(Response response, String requestedRange) {
        Matcher match = CONTENT_RANGE.matcher(response.header("Content-Range", ""));
        if (!match.matches() || !("bytes=" + match.group(1) + "-").equals(requestedRange)) {
            return -1;
        }
        try {
            long start = Long.parseLong(match.group(1));
            long end = Long.parseLong(match.group(2));
            long total = Long.parseLong(match.group(3));
            if (start <= end && end == total - 1 && response.body().contentLength() == total - start) {
                return total;
            }
        } catch (NumberFormatException e) {
            return -1;
        }
        return -1;
    }
}
