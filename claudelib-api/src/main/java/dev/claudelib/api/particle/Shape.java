package dev.claudelib.api.particle;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Random;
import org.bukkit.util.Vector;

/**
 * Immutable cloud of points relative to an origin, in drawing order (lines go from start to end, circles
 * go around), so a {@link ParticleFrame#draw(ParticleEffect, Shape, double, double) portion} draws it
 * progressively. Points are precomputed once; transforms return new shapes.
 *
 * <p>Axes: Y is up. Horizontal shapes ({@link #circle}, {@link #disc}, {@link #polygon}, {@link #star})
 * lie in the XZ plane; flat "picture" shapes ({@link #cross}, {@link #heart}) lie in the XY plane facing +Z.
 * Angles are in degrees.
 *
 * <pre>{@code
 * Shape ring = Shape.circle(1.5, 40);                              // horizontal ring, radius 1.5
 * Shape halo = ring.scale(0.4).translate(0, 2.2, 0);               // small ring above the head
 * Shape tilted = Shape.circle(1, 30).rotateX(90);                  // vertical ring
 * Shape cage = Shape.circle(1, 8).plus(Shape.circle(1, 8).translate(0, 2, 0));
 * frame.draw(ParticleEffect.dust(Color.RED, 1f), halo.rotateY(frame.tick() * 6));
 * }</pre>
 */
public final class Shape {

    private static final Shape EMPTY = new Shape(new double[0]);
    private static final Shape POINT = new Shape(new double[3]);
    private static final double GOLDEN_ANGLE = Math.PI * (3 - Math.sqrt(5));

    private final double[] xyz;

    private Shape(double[] xyz) {
        this.xyz = xyz;
    }

    // ---- factories -------------------------------------------------------------------------

    /**
     * Shape from packed coordinates {@code x0, y0, z0, x1, y1, z1, ...}.
     *
     * <pre>{@code Shape two = Shape.of(0, 0, 0, 0, 1, 0); }</pre>
     *
     * @param xyz packed coordinates (length must be a multiple of 3)
     * @return shape
     */
    public static Shape of(double... xyz) {
        if (xyz.length % 3 != 0) {
            throw new IllegalArgumentException("Coordinate count must be a multiple of 3");
        }
        return new Shape(xyz.clone());
    }

    /**
     * Shape from vectors.
     *
     * <pre>{@code Shape s = Shape.of(List.of(new Vector(0, 1, 0), new Vector(1, 1, 0))); }</pre>
     *
     * @param points points
     * @return shape
     */
    public static Shape of(Collection<Vector> points) {
        double[] out = new double[points.size() * 3];
        int i = 0;
        for (Vector v : points) {
            out[i++] = v.getX();
            out[i++] = v.getY();
            out[i++] = v.getZ();
        }
        return new Shape(out);
    }

    /**
     * No points.
     *
     * <pre>{@code Shape s = Shape.empty(); }</pre>
     *
     * @return empty shape
     */
    public static Shape empty() {
        return EMPTY;
    }

    /**
     * The origin itself.
     *
     * <pre>{@code Shape s = Shape.point().translate(0, 2, 0); }</pre>
     *
     * @return one point at 0,0,0
     */
    public static Shape point() {
        return POINT;
    }

    /**
     * Straight line, both ends included.
     *
     * <pre>{@code Shape beam = Shape.line(new Vector(0, 0, 0), new Vector(0, 5, 0), 25); }</pre>
     *
     * @param from   start
     * @param to     end
     * @param points number of points (at least 2)
     * @return shape
     */
    public static Shape line(Vector from, Vector to, int points) {
        int n = Math.max(2, points);
        double[] out = new double[n * 3];
        for (int i = 0; i < n; i++) {
            double t = i / (double) (n - 1);
            out[i * 3] = from.getX() + (to.getX() - from.getX()) * t;
            out[i * 3 + 1] = from.getY() + (to.getY() - from.getY()) * t;
            out[i * 3 + 2] = from.getZ() + (to.getZ() - from.getZ()) * t;
        }
        return new Shape(out);
    }

    /**
     * Horizontal circle (ring) around the origin, starting at +X.
     *
     * <pre>{@code Shape ring = Shape.circle(1.5, 40); }</pre>
     *
     * @param radius radius
     * @param points number of points
     * @return shape
     */
    public static Shape circle(double radius, int points) {
        return arc(radius, 0, 360, points, false);
    }

    /**
     * Horizontal arc from {@code startDeg} to {@code endDeg} (both included).
     *
     * <pre>{@code Shape half = Shape.arc(2, 0, 180, 20); }</pre>
     *
     * @param radius   radius
     * @param startDeg start angle (0 = +X, 90 = +Z)
     * @param endDeg   end angle
     * @param points   number of points
     * @return shape
     */
    public static Shape arc(double radius, double startDeg, double endDeg, int points) {
        return arc(radius, startDeg, endDeg, points, true);
    }

    private static Shape arc(double radius, double startDeg, double endDeg, int points, boolean inclusive) {
        int n = Math.max(1, points);
        double start = Math.toRadians(startDeg);
        double span = Math.toRadians(endDeg - startDeg);
        double div = inclusive && n > 1 ? n - 1 : n;
        double[] out = new double[n * 3];
        for (int i = 0; i < n; i++) {
            double a = start + span * i / div;
            out[i * 3] = Math.cos(a) * radius;
            out[i * 3 + 2] = Math.sin(a) * radius;
        }
        return new Shape(out);
    }

    /**
     * Filled horizontal disc (evenly spread sunflower pattern).
     *
     * <pre>{@code Shape floor = Shape.disc(2, 60); }</pre>
     *
     * @param radius radius
     * @param points number of points
     * @return shape
     */
    public static Shape disc(double radius, int points) {
        int n = Math.max(1, points);
        double[] out = new double[n * 3];
        for (int i = 0; i < n; i++) {
            double r = radius * Math.sqrt((i + 0.5) / n);
            double a = i * GOLDEN_ANGLE;
            out[i * 3] = Math.cos(a) * r;
            out[i * 3 + 2] = Math.sin(a) * r;
        }
        return new Shape(out);
    }

    /**
     * Sphere surface with evenly spread points (Fibonacci sphere), centred on the origin.
     *
     * <pre>{@code Shape bubble = Shape.sphere(1.2, 80).translate(0, 1, 0); }</pre>
     *
     * @param radius radius
     * @param points number of points
     * @return shape
     */
    public static Shape sphere(double radius, int points) {
        int n = Math.max(1, points);
        double[] out = new double[n * 3];
        for (int i = 0; i < n; i++) {
            double y = n == 1 ? 0 : 1 - 2.0 * i / (n - 1);
            double r = Math.sqrt(Math.max(0, 1 - y * y));
            double a = i * GOLDEN_ANGLE;
            out[i * 3] = Math.cos(a) * r * radius;
            out[i * 3 + 1] = y * radius;
            out[i * 3 + 2] = Math.sin(a) * r * radius;
        }
        return new Shape(out);
    }

    /**
     * Rising spiral from y=0 to y=height.
     *
     * <pre>{@code Shape spiral = Shape.helix(0.8, 2.2, 3, 60); }</pre>
     *
     * @param radius radius
     * @param height total height
     * @param turns  full turns
     * @param points number of points
     * @return shape
     */
    public static Shape helix(double radius, double height, double turns, int points) {
        int n = Math.max(2, points);
        double[] out = new double[n * 3];
        for (int i = 0; i < n; i++) {
            double t = i / (double) (n - 1);
            double a = t * turns * 2 * Math.PI;
            out[i * 3] = Math.cos(a) * radius;
            out[i * 3 + 1] = t * height;
            out[i * 3 + 2] = Math.sin(a) * radius;
        }
        return new Shape(out);
    }

    /**
     * Regular horizontal polygon outline.
     *
     * <pre>{@code Shape hexagon = Shape.polygon(6, 1.5, 6); }</pre>
     *
     * @param sides         number of sides (at least 3)
     * @param radius        corner distance from the centre
     * @param pointsPerSide points per side
     * @return shape
     */
    public static Shape polygon(int sides, double radius, int pointsPerSide) {
        int s = Math.max(3, sides);
        List<Vector> corners = new ArrayList<>();
        for (int i = 0; i <= s; i++) {
            double a = 2 * Math.PI * i / s;
            corners.add(new Vector(Math.cos(a) * radius, 0, Math.sin(a) * radius));
        }
        return path(corners, pointsPerSide);
    }

    /**
     * Horizontal star outline.
     *
     * <pre>{@code Shape star = Shape.star(5, 2, 0.8, 6); }</pre>
     *
     * @param spikes        number of spikes (at least 2)
     * @param outer         spike radius
     * @param inner         valley radius
     * @param pointsPerEdge points per edge
     * @return shape
     */
    public static Shape star(int spikes, double outer, double inner, int pointsPerEdge) {
        int s = Math.max(2, spikes);
        List<Vector> corners = new ArrayList<>();
        for (int i = 0; i <= s * 2; i++) {
            double a = Math.PI * i / s;
            double r = i % 2 == 0 ? outer : inner;
            corners.add(new Vector(Math.cos(a) * r, 0, Math.sin(a) * r));
        }
        return path(corners, pointsPerEdge);
    }

    /**
     * Cube edges (wireframe) centred on the origin.
     *
     * <pre>{@code Shape box = Shape.cube(1.2, 6).translate(0, 1, 0); }</pre>
     *
     * @param size          edge length
     * @param pointsPerEdge points per edge
     * @return shape
     */
    public static Shape cube(double size, int pointsPerEdge) {
        double h = size / 2;
        double[][] c = {
                {-h, -h, -h}, {h, -h, -h}, {h, -h, h}, {-h, -h, h},
                {-h, h, -h}, {h, h, -h}, {h, h, h}, {-h, h, h}};
        int[][] edges = {{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
        Shape out = EMPTY;
        for (int[] e : edges) {
            out = out.plus(line(new Vector(c[e[0]][0], c[e[0]][1], c[e[0]][2]),
                    new Vector(c[e[1]][0], c[e[1]][1], c[e[1]][2]), pointsPerEdge));
        }
        return out;
    }

    /**
     * An "X" in the XY plane centred on the origin.
     *
     * <pre>{@code Shape x = Shape.cross(0.8, 8).translate(0, 2.6, 0); }</pre>
     *
     * @param size         width and height
     * @param pointsPerArm points per diagonal
     * @return shape
     */
    public static Shape cross(double size, int pointsPerArm) {
        double h = size / 2;
        return line(new Vector(-h, h, 0), new Vector(h, -h, 0), pointsPerArm)
                .plus(line(new Vector(h, h, 0), new Vector(-h, -h, 0), pointsPerArm));
    }

    /**
     * Heart outline in the XY plane centred on the origin.
     *
     * <pre>{@code Shape heart = Shape.heart(1, 50).translate(0, 2.5, 0); }</pre>
     *
     * @param size   approximate width
     * @param points number of points
     * @return shape
     */
    public static Shape heart(double size, int points) {
        int n = Math.max(4, points);
        double k = size / 34.0;
        double[] out = new double[n * 3];
        for (int i = 0; i < n; i++) {
            double t = 2 * Math.PI * i / n;
            double s = Math.sin(t);
            out[i * 3] = 16 * s * s * s * k;
            out[i * 3 + 1] = (13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t)) * k;
        }
        return new Shape(out);
    }

    /**
     * Jagged lightning bolt from (0, height, 0) down to the origin. The same seed gives the same bolt.
     *
     * <pre>{@code Shape bolt = Shape.lightning(10, 8, 0.6, 5, 42L); }</pre>
     *
     * @param height            top height
     * @param segments          zig-zag segments
     * @param jitter            max sideways offset of a joint
     * @param pointsPerSegment  points per segment
     * @param seed              random seed
     * @return shape
     */
    public static Shape lightning(double height, int segments, double jitter, int pointsPerSegment, long seed) {
        Random random = new Random(seed);
        int s = Math.max(1, segments);
        List<Vector> joints = new ArrayList<>();
        for (int i = 0; i <= s; i++) {
            double y = height * (1 - i / (double) s);
            boolean end = i == 0 || i == s;
            joints.add(new Vector(end ? 0 : (random.nextDouble() * 2 - 1) * jitter, y,
                    end ? 0 : (random.nextDouble() * 2 - 1) * jitter));
        }
        return path(joints, pointsPerSegment);
    }

    /**
     * Polyline through the given corners.
     *
     * <pre>{@code Shape zigzag = Shape.path(List.of(new Vector(0, 0, 0), new Vector(1, 1, 0), new Vector(2, 0, 0)), 8); }</pre>
     *
     * @param corners          corners in order
     * @param pointsPerSegment points per segment (shared corners are not duplicated)
     * @return shape
     */
    public static Shape path(List<Vector> corners, int pointsPerSegment) {
        if (corners.isEmpty()) {
            return EMPTY;
        }
        if (corners.size() == 1) {
            return of(corners);
        }
        int per = Math.max(2, pointsPerSegment);
        double[] out = new double[((per - 1) * (corners.size() - 1) + 1) * 3];
        int idx = 0;
        for (int c = 0; c < corners.size() - 1; c++) {
            Vector a = corners.get(c);
            Vector b = corners.get(c + 1);
            for (int i = 0; i < per - 1; i++) {
                double t = i / (double) (per - 1);
                out[idx++] = a.getX() + (b.getX() - a.getX()) * t;
                out[idx++] = a.getY() + (b.getY() - a.getY()) * t;
                out[idx++] = a.getZ() + (b.getZ() - a.getZ()) * t;
            }
        }
        Vector last = corners.get(corners.size() - 1);
        out[idx++] = last.getX();
        out[idx++] = last.getY();
        out[idx] = last.getZ();
        return new Shape(out);
    }

    // ---- access ----------------------------------------------------------------------------

    /** @return number of points */
    public int size() {
        return xyz.length / 3;
    }

    /** @return whether there are no points */
    public boolean isEmpty() {
        return xyz.length == 0;
    }

    /**
     * X of point {@code i}.
     *
     * <pre>{@code double x = shape.x(0); }</pre>
     *
     * @param i index
     * @return x
     */
    public double x(int i) {
        return xyz[i * 3];
    }

    /**
     * Y of point {@code i}.
     *
     * <pre>{@code double y = shape.y(0); }</pre>
     *
     * @param i index
     * @return y
     */
    public double y(int i) {
        return xyz[i * 3 + 1];
    }

    /**
     * Z of point {@code i}.
     *
     * <pre>{@code double z = shape.z(0); }</pre>
     *
     * @param i index
     * @return z
     */
    public double z(int i) {
        return xyz[i * 3 + 2];
    }

    /**
     * Points as new vectors.
     *
     * <pre>{@code shape.points().forEach(v -> loc.clone().add(v)); }</pre>
     *
     * @return list of copies
     */
    public List<Vector> points() {
        List<Vector> out = new ArrayList<>(size());
        for (int i = 0; i < size(); i++) {
            out.add(new Vector(x(i), y(i), z(i)));
        }
        return out;
    }

    // ---- transforms ------------------------------------------------------------------------

    /**
     * Moved copy.
     *
     * <pre>{@code shape.translate(0, 1, 0) }</pre>
     *
     * @param dx X
     * @param dy Y
     * @param dz Z
     * @return copy
     */
    public Shape translate(double dx, double dy, double dz) {
        double[] out = xyz.clone();
        for (int i = 0; i < out.length; i += 3) {
            out[i] += dx;
            out[i + 1] += dy;
            out[i + 2] += dz;
        }
        return new Shape(out);
    }

    /**
     * Uniformly scaled copy (around the origin).
     *
     * <pre>{@code shape.scale(2) }</pre>
     *
     * @param factor factor
     * @return copy
     */
    public Shape scale(double factor) {
        return scale(factor, factor, factor);
    }

    /**
     * Scaled copy per axis (around the origin).
     *
     * <pre>{@code Shape.circle(1, 30).scale(2, 1, 1)   // ellipse }</pre>
     *
     * @param fx X factor
     * @param fy Y factor
     * @param fz Z factor
     * @return copy
     */
    public Shape scale(double fx, double fy, double fz) {
        double[] out = xyz.clone();
        for (int i = 0; i < out.length; i += 3) {
            out[i] *= fx;
            out[i + 1] *= fy;
            out[i + 2] *= fz;
        }
        return new Shape(out);
    }

    /**
     * Copy rotated around the X axis.
     *
     * <pre>{@code Shape.circle(1, 30).rotateX(90)   // vertical ring facing +Z }</pre>
     *
     * @param degrees angle
     * @return copy
     */
    public Shape rotateX(double degrees) {
        double r = Math.toRadians(degrees);
        double cos = Math.cos(r);
        double sin = Math.sin(r);
        double[] out = xyz.clone();
        for (int i = 0; i < out.length; i += 3) {
            double y = out[i + 1];
            double z = out[i + 2];
            out[i + 1] = y * cos - z * sin;
            out[i + 2] = y * sin + z * cos;
        }
        return new Shape(out);
    }

    /**
     * Copy rotated around the Y (vertical) axis.
     *
     * <pre>{@code shape.rotateY(frame.tick() * 8)   // spin }</pre>
     *
     * @param degrees angle
     * @return copy
     */
    public Shape rotateY(double degrees) {
        double r = Math.toRadians(degrees);
        double cos = Math.cos(r);
        double sin = Math.sin(r);
        double[] out = xyz.clone();
        for (int i = 0; i < out.length; i += 3) {
            double x = out[i];
            double z = out[i + 2];
            out[i] = x * cos + z * sin;
            out[i + 2] = -x * sin + z * cos;
        }
        return new Shape(out);
    }

    /**
     * Copy rotated around the Z axis.
     *
     * <pre>{@code shape.rotateZ(45) }</pre>
     *
     * @param degrees angle
     * @return copy
     */
    public Shape rotateZ(double degrees) {
        double r = Math.toRadians(degrees);
        double cos = Math.cos(r);
        double sin = Math.sin(r);
        double[] out = xyz.clone();
        for (int i = 0; i < out.length; i += 3) {
            double x = out[i];
            double y = out[i + 1];
            out[i] = x * cos - y * sin;
            out[i + 1] = x * sin + y * cos;
        }
        return new Shape(out);
    }

    /**
     * Copy turned like an entity's head: XY-plane shapes then face the yaw/pitch direction
     * ({@code frame.yaw()}, {@code location.getYaw()}).
     *
     * <pre>{@code Shape.heart(1, 40).face(frame.yaw(), 0).translate(0, 2.5, 0) }</pre>
     *
     * @param yaw   Minecraft yaw
     * @param pitch Minecraft pitch
     * @return copy
     */
    public Shape face(float yaw, float pitch) {
        return rotateX(pitch).rotateY(-yaw);
    }

    /**
     * This shape followed by another one.
     *
     * <pre>{@code Shape.circle(1, 20).plus(Shape.circle(1, 20).translate(0, 2, 0)) }</pre>
     *
     * @param other other shape
     * @return combined copy
     */
    public Shape plus(Shape other) {
        if (other.isEmpty()) {
            return this;
        }
        if (isEmpty()) {
            return other;
        }
        double[] out = Arrays.copyOf(xyz, xyz.length + other.xyz.length);
        System.arraycopy(other.xyz, 0, out, xyz.length, other.xyz.length);
        return new Shape(out);
    }

    /**
     * Part of the shape in drawing order, e.g. {@code portion(0, 0.5)} is the first half.
     *
     * <pre>{@code bolt.portion(0, frame.progress())   // grows from top to bottom }</pre>
     *
     * @param from start fraction 0..1
     * @param to   end fraction 0..1
     * @return copy
     */
    public Shape portion(double from, double to) {
        int n = size();
        int a = (int) Math.floor(Math.max(0, Math.min(1, from)) * n);
        int b = (int) Math.ceil(Math.max(0, Math.min(1, to)) * n);
        if (b <= a) {
            return EMPTY;
        }
        return new Shape(Arrays.copyOfRange(xyz, a * 3, b * 3));
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Shape s && Arrays.equals(xyz, s.xyz);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(xyz);
    }

    @Override
    public String toString() {
        return "Shape[" + size() + " points]";
    }
}
