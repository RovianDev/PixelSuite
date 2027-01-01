package io.github.pixelsuite;

final class GoogleFeedGate {
    private GoogleFeedGate() {}

    static boolean on() {
        try { return !FeedHome.sOn && PatronGate.ok(null); } catch (Throwable t) { return false; }
    }
}
