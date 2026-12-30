package de.danoeh.antennapod.playback.service.internal;

import androidx.annotation.OptIn;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.cache.Cache;
import de.danoeh.antennapod.net.common.IvooxMedia;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@OptIn(markerClass = UnstableApi.class)
@RunWith(RobolectricTestRunner.class)
public class IvooxStreamResolverTest {
    private static final String RSS = "https://www.ivoox.com/plantas_mf_185457097_feed_1.mp3";
    private static final String WEB = "https://www.ivoox.com/listen_mn_185457097_1.mp3";
    private final DataSpec start = new DataSpec.Builder().setUri(RSS).setKey(RSS).build();
    private final Cache cache = mock(Cache.class);
    private final IvooxMedia media = mock(IvooxMedia.class);
    private final ExoPlayerUtils.ApMediaSourceFactory.IvooxStreamResolver resolver =
            new ExoPlayerUtils.ApMediaSourceFactory.IvooxStreamResolver(media, cache);

    @Test
    public void keepsSameStreamAndSeparateCacheKeyWhenSeekingBeyondPreview() {
        when(media.getWebUrl()).thenReturn(WEB);
        when(media.resolveStreamUrl()).thenReturn(WEB);
        assertEquals(WEB, resolver.resolveDataSpec(start).uri.toString());
        DataSpec seek = resolver.resolveDataSpec(start.subrange(20000000, 8192));
        assertEquals(WEB, seek.uri.toString());
        assertEquals(WEB, seek.key);
        assertEquals(20000000, seek.position);
        assertEquals(8192, seek.length);
        verify(media).resolveStreamUrl();
    }

    @Test
    public void reopensCachedFullAudioWithoutNetworkLookup() {
        when(media.getWebUrl()).thenReturn(WEB);
        when(cache.isCached(WEB, 20000000, 1)).thenReturn(true);
        DataSpec seek = resolver.resolveDataSpec(start.subrange(20000000, 8192));
        assertEquals(WEB, seek.uri.toString());
        assertEquals(WEB, seek.key);
        verify(media, never()).resolveStreamUrl();
    }

    @Test
    public void cachedPreviewDoesNotPreventLookingForFullAudio() {
        when(media.getWebUrl()).thenReturn(WEB);
        when(cache.isCached(RSS, 0, 1)).thenReturn(true);
        when(media.resolveStreamUrl()).thenReturn(WEB);
        assertEquals(WEB, resolver.resolveDataSpec(start).key);
        verify(media).resolveStreamUrl();
    }
}
