package android.view;
public final class SurfaceControl implements android.os.Parcelable {
    public static final Creator<SurfaceControl> CREATOR = null;
    public SurfaceControl(SurfaceControl other, String site) { throw new RuntimeException("stub"); }
    @Override public int describeContents() { throw new RuntimeException("stub"); }
    @Override public void writeToParcel(android.os.Parcel out, int flags) { throw new RuntimeException("stub"); }
    public void release() { throw new RuntimeException("stub"); }
    public static class Builder {
        public Builder() { throw new RuntimeException("stub"); }
        public Builder setName(String name) { throw new RuntimeException("stub"); }
        public Builder setParent(SurfaceControl parent) { throw new RuntimeException("stub"); }
        public Builder setBufferSize(int width, int height) { throw new RuntimeException("stub"); }
        public Builder setFormat(int format) { throw new RuntimeException("stub"); }
        public Builder setOpaque(boolean opaque) { throw new RuntimeException("stub"); }
        public SurfaceControl build() { throw new RuntimeException("stub"); }
    }
    public static class Transaction implements java.io.Closeable {
        public Transaction() { throw new RuntimeException("stub"); }
        public void apply() { throw new RuntimeException("stub"); }
        public Transaction setLayer(SurfaceControl sc, int z) { throw new RuntimeException("stub"); }
        public Transaction setVisibility(SurfaceControl sc, boolean visible) { throw new RuntimeException("stub"); }
        public Transaction reparent(SurfaceControl sc, SurfaceControl parent) { throw new RuntimeException("stub"); }
        @Override public void close() { throw new RuntimeException("stub"); }
    }
}
