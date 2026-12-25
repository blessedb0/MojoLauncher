package git.artdeell.mojo.multirt;

import git.artdeell.mojo.Tools;
import git.artdeell.voidlauncher.runtime.VoidRuntimeDescriptor;

/** @deprecated Use the VOID-owned runtime descriptor through VoidRuntimeManager. */
@Deprecated
public class Runtime extends VoidRuntimeDescriptor {
    public Runtime(String name) {
        super(name);
    }

    Runtime(String name, String versionString, String arch, int javaVersion) {
        super(name, versionString, arch, javaVersion);
    }
}
