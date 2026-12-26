package git.artdeell.mojo.game.renderer;

/**
 * Compatibility facade for the historical renderer type.
 * The active game renderer implementation is maintained by VOID.
 */
@Deprecated
public class GameRenderer extends git.artdeell.voidlauncher.game.renderer.VoidGameRenderer {
    public GameRenderer(String currentRenderer) {
        super(currentRenderer);
    }
}
