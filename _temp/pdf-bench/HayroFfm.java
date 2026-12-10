import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.invoke.MethodHandle;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

import static java.lang.foreign.ValueLayout.ADDRESS;
import static java.lang.foreign.ValueLayout.JAVA_BYTE;
import static java.lang.foreign.ValueLayout.JAVA_DOUBLE;
import static java.lang.foreign.ValueLayout.JAVA_FLOAT;
import static java.lang.foreign.ValueLayout.JAVA_INT;
import static java.lang.foreign.ValueLayout.JAVA_LONG;
import static java.lang.foreign.ValueLayout.JAVA_SHORT;

/** Calls the woka_hayro shim through FFM (R111-003). Args: library, pdf, pages, [password], [png]. */
public class HayroFfm {
    public static void main(String[] args) throws Throwable {
        Linker linker = Linker.nativeLinker();
        try (Arena arena = Arena.ofConfined()) {
            SymbolLookup lib = SymbolLookup.libraryLookup(Path.of(args[0]), arena);
            MethodHandle open = linker.downcallHandle(lib.find("woka_hayro_open").orElseThrow(),
                FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_LONG, ADDRESS, ADDRESS));
            MethodHandle count = linker.downcallHandle(lib.find("woka_hayro_page_count").orElseThrow(),
                FunctionDescriptor.of(JAVA_INT, ADDRESS));
            MethodHandle size = linker.downcallHandle(lib.find("woka_hayro_page_size").orElseThrow(),
                FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, ADDRESS, ADDRESS));
            MethodHandle render = linker.downcallHandle(lib.find("woka_hayro_render").orElseThrow(),
                FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, JAVA_DOUBLE, JAVA_DOUBLE, JAVA_DOUBLE,
                    JAVA_SHORT, JAVA_SHORT, ADDRESS));
            MethodHandle close = linker.downcallHandle(lib.find("woka_hayro_close").orElseThrow(),
                FunctionDescriptor.ofVoid(ADDRESS));
            long t0 = System.nanoTime();
            byte[] bytes = Files.readAllBytes(Path.of(args[1]));
            MemorySegment data = arena.allocateFrom(JAVA_BYTE, bytes);
            MemorySegment secret = args.length > 3 && !args[3].isEmpty() ? arena.allocateFrom(args[3]) : MemorySegment.NULL;
            MemorySegment out = arena.allocate(ADDRESS);
            int status = (int) open.invokeExact(data, (long) bytes.length, secret, out);
            System.out.printf("open\t%d\t%.1f ms%n", status, (System.nanoTime() - t0) / 1e6);
            if (status != 0) return;
            MemorySegment doc = out.get(ADDRESS, 0);
            int pages = (int) count.invokeExact(doc);
            MemorySegment w = arena.allocate(JAVA_FLOAT), h = arena.allocate(JAVA_FLOAT);
            int limit = Math.min(pages, Integer.parseInt(args[2]));
            long total = 0;
            for (int i = 0; i < limit; i++) {
                int sized = (int) size.invokeExact(doc, i, w, h);
                int pw = Math.round(w.get(JAVA_FLOAT, 0) * 2), ph = Math.round(h.get(JAVA_FLOAT, 0) * 2);
                try (Arena page = Arena.ofConfined()) {
                    MemorySegment pixels = page.allocate((long) pw * ph * 4);
                    long t = System.nanoTime();
                    int drawn = (int) render.invokeExact(doc, i, 2.0, 0.0, 0.0, (short) pw, (short) ph, pixels);
                    total += System.nanoTime() - t;
                    if (i == 0 && args.length > 4) save(pixels, pw, ph, args[4]);
                    if (drawn != 0 || sized != 0) System.out.printf("page %d status %d/%d%n", i, sized, drawn);
                }
            }
            System.out.printf("pages\t%d\trendered\t%d\tms\t%.0f%n", pages, limit, total / 1e6);
            close.invokeExact(doc);
        }
    }

    static void save(MemorySegment pixels, int width, int height, String png) throws Exception {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                long at = ((long) y * width + x) * 4;
                int r = pixels.get(JAVA_BYTE, at) & 255, g = pixels.get(JAVA_BYTE, at + 1) & 255;
                image.setRGB(x, y, r << 16 | g << 8 | (pixels.get(JAVA_BYTE, at + 2) & 255));
            }
        }
        ImageIO.write(image, "png", new File(png));
    }
}
