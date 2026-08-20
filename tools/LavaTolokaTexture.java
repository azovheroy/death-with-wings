import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;

public final class LavaTolokaTexture {
    private LavaTolokaTexture() {
    }

    public static void main(String[] args) throws Exception {
        BufferedImage image = ImageIO.read(new File(args[0]));
        BufferedImage output = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
        output.getGraphics().drawImage(image, 0, 0, null);
        int orange = 0xFFFF9900;
        for (int x = 8; x <= 88; x++) {
            output.setRGB(x, 0, orange);
        }
        ImageIO.write(output, "PNG", new File(args[1]));
    }
}
