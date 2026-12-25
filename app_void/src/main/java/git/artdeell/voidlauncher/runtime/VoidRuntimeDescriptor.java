package git.artdeell.voidlauncher.runtime;

import java.util.Objects;

/** Immutable description of an installed Java runtime owned by the VOID runtime subsystem. */
public class VoidRuntimeDescriptor {
    public final String name;
    public final String versionString;
    public final String arch;
    public final int javaVersion;

    public VoidRuntimeDescriptor(String name) {
        this(name, null, null, 0);
    }

    public VoidRuntimeDescriptor(String name, String versionString, String arch, int javaVersion) {
        if (name == null) throw new IllegalArgumentException("Runtime name cannot be null");
        this.name = name;
        this.versionString = versionString;
        this.arch = arch;
        this.javaVersion = javaVersion;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof VoidRuntimeDescriptor)) return false;
        VoidRuntimeDescriptor runtime = (VoidRuntimeDescriptor) other;
        return name.equals(runtime.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name);
    }
}
