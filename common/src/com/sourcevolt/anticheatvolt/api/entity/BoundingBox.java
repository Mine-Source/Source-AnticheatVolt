package com.sourcevolt.anticheatvolt.api.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;

import com.sourcevolt.anticheatvolt.api.block.Block;
import com.sourcevolt.anticheatvolt.api.block.BlockChecker;
import com.sourcevolt.anticheatvolt.api.location.Vector;
import com.sourcevolt.anticheatvolt.api.location.World;
import com.sourcevolt.anticheatvolt.api.maths.Point;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.logger.Debug;

public class BoundingBox {

	private final double minX, minY, minZ;
	private final double maxX, maxY, maxZ;

	public BoundingBox(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
		this.minX = minX;
		this.minY = minY;
		this.minZ = minZ;
		this.maxX = maxX;
		this.maxY = maxY;
		this.maxZ = maxZ;
	}

	/**
	 * Create a new bounding box while computing two bounding box
	 * 
	 * @param a
	 *            the first bounding box
	 * @param b
	 *            the second bounding box
	 * @param f
	 *            the function to know if we need min and max values
	 */
	public BoundingBox(BoundingBox a, BoundingBox b, BiFunction<Double, Double, Double> f) {
		this(f.apply(a.minX, b.minX), f.apply(a.minY, b.minY), f.apply(a.minZ, b.minZ), f.apply(a.maxX, b.maxX),
				f.apply(a.maxY, b.maxY), f.apply(a.maxZ, b.maxZ));
	}

	/**
	 * Get minimum X
	 * 
	 * @return min X
	 */
	public double getMinX() {
		return minX;
	}

	/**
	 * Get minimum Y
	 * 
	 * @return min Y
	 */
	public double getMinY() {
		return minY;
	}

	/**
	 * Get minimum Z
	 * 
	 * @return min Z
	 */
	public double getMinZ() {
		return minZ;
	}

	/**
	 * Get maximum X
	 * 
	 * @return max X
	 */
	public double getMaxX() {
		return maxX;
	}

	/**
	 * Get maximum Y
	 * 
	 * @return max Y
	 */
	public double getMaxY() {
		return maxY;
	}

	/**
	 * Get maximum Z
	 * 
	 * @return max Z
	 */
	public double getMaxZ() {
		return maxZ;
	}
	
	/**
	 * Create new bounding box with expanded values
	 * 
	 * @param size the size to add
	 * @return new bounding box
	 */
	public BoundingBox expand(double size) {
		return expand(size, size, size);
	}

	
	/**
	 * Create new bounding box with expanded values
	 * 
	 * @param x the x value to add
	 * @param y the y value to add
	 * @param z the z value to add
	 * @return new bounding box
	 */
	public BoundingBox expand(double x, double y, double z) {
		return new BoundingBox(minX - x, minY - y, minZ - z, maxX + x, maxY + y, maxZ + z);
	}

	
	/**
	 * Create new bounding box with reduced values
	 * 
	 * @param size the size to remove
	 * @return new bounding box
	 */
	public BoundingBox reduce(double size) {
		return reduce(size, size, size);
	}

	
	/**
	 * Create new bounding box with reduced values
	 * 
	 * @param x the x value to remove
	 * @param y the y value to remove
	 * @param z the z value to remove
	 * @return new bounding box
	 */
	public BoundingBox reduce(double x, double y, double z) {
		return new BoundingBox(minX + x, minY + y, minZ + z, maxX - x, maxY - y, maxZ - z);
	}
	
	public List<Point> getAllPoints(){
		List<Point> list = new ArrayList<>();
		list.add(new Point(minX, minY, minZ));
		list.add(new Point(minX, minY, maxZ));
		list.add(new Point(minX, maxY, minZ));
		list.add(new Point(minX, maxY, maxZ));
		list.add(new Point(maxX, maxY, minZ));
		list.add(new Point(maxX, minY, minZ));
		list.add(new Point(maxX, minY, maxZ));
		list.add(new Point(maxX, maxY, maxZ));
		return list;
	}

	/**
	 * Get minimum position as point
	 * 
	 * @return min point
	 */
	public Point getMin() {
		return new Point(minX, minY, minZ);
	}

	/**
	 * Get centered point (in X/Y/Z)
	 * 
	 * @return center mid point
	 */
	public Point getMid() {
		return new Point((minX + maxX) / 2, (minY + maxY) / 2, (minZ + maxZ) / 2);
	}

	/**
	 * Get maximum position as point
	 * 
	 * @return max point
	 */
	public Point getMax() {
		return new Point(maxX, maxY, maxZ);
	}

	public boolean isIn(Point p) {
		return isIn(p.x, p.y, p.z);
	}

	public boolean isCollide(BoundingBox bb) {
		if (bb == null || !hasFiniteBounds() || !bb.hasFiniteBounds()) {
			return false;
		}
		return Math.min(minX, maxX) <= Math.max(bb.minX, bb.maxX)
				&& Math.max(minX, maxX) >= Math.min(bb.minX, bb.maxX)
				&& Math.min(minY, maxY) <= Math.max(bb.minY, bb.maxY)
				&& Math.max(minY, maxY) >= Math.min(bb.minY, bb.maxY)
				&& Math.min(minZ, maxZ) <= Math.max(bb.minZ, bb.maxZ)
				&& Math.max(minZ, maxZ) >= Math.min(bb.minZ, bb.maxZ);
	}

	public boolean isIn(double x, double y, double z) {
		return hasFiniteBounds() && Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)
				&& (Math.min(minX, maxX) <= x && x <= Math.max(minX, maxX))
				&& (Math.min(minY, maxY) <= y && y <= Math.max(minY, maxY))
				&& (Math.min(minZ, maxZ) <= z && z <= Math.max(minZ, maxZ));
	}

	public Point getNearestPoint(Point other) {
		if (other == null || !hasFiniteBounds()
				|| !Double.isFinite(other.x) || !Double.isFinite(other.y) || !Double.isFinite(other.z)) {
			throw new IllegalArgumentException("Point and bounding box coordinates must be finite");
		}
		return new Point(
				clamp(other.x, Math.min(minX, maxX), Math.max(minX, maxX)),
				clamp(other.y, Math.min(minY, maxY), Math.max(minY, maxY)),
				clamp(other.z, Math.min(minZ, maxZ), Math.max(minZ, maxZ)));
	}

	private boolean hasFiniteBounds() {
		return Double.isFinite(minX) && Double.isFinite(minY) && Double.isFinite(minZ)
				&& Double.isFinite(maxX) && Double.isFinite(maxY) && Double.isFinite(maxZ);
	}

	private double clamp(double value, double min, double max) {
		return Math.max(min, Math.min(max, value));
	}

	/**
	 * Get head point where does the attack comes from
	 * 
	 * @return the point of the player head
	 */
	public Point getAsHeadPoint() {
		return new Point((minX + maxX) / 2, maxY - 0.3, (minZ + maxZ) / 2);
	}
	
	/**
	 * Get intersection point between actual bounding box and the given player
	 * 
	 * @param p player that attack
	 * @return point of intersection or null if failed to find it
	 */
	public Point getIntersectPoint(Player p) {
		return getIntersectPoint(p.getBoundingBox().getAsHeadPoint(), p.getEyeLocation().getDirection());
	}
	
	/**
	 * Get intersection point between actual bounding box and given point/vector
	 * 
	 * @param begin the point where the attack comes from
	 * @param dir the vector where entity was looking at
	 * @return intersection point
	 */
	public Point getIntersectPoint(Point begin, Vector dir) {
		if (begin == null || dir == null || !hasFiniteBounds()
				|| !Double.isFinite(begin.x) || !Double.isFinite(begin.y) || !Double.isFinite(begin.z)
				|| !Double.isFinite(dir.getX()) || !Double.isFinite(dir.getY()) || !Double.isFinite(dir.getZ())) {
			return null;
		}

		double[] origin = { begin.x, begin.y, begin.z };
		double[] direction = { dir.getX(), dir.getY(), dir.getZ() };
		double[] minimum = { Math.min(minX, maxX), Math.min(minY, maxY), Math.min(minZ, maxZ) };
		double[] maximum = { Math.max(minX, maxX), Math.max(minY, maxY), Math.max(minZ, maxZ) };

		double entry = 0.0D;
		double exit = Double.POSITIVE_INFINITY;
		boolean hasDirection = false;
		for (int axis = 0; axis < 3; axis++) {
			double component = direction[axis];
			if (Math.abs(component) < 1.0E-12D) {
				if (origin[axis] < minimum[axis] || origin[axis] > maximum[axis]) {
					return null;
				}
				continue;
			}

			hasDirection = true;
			double first = (minimum[axis] - origin[axis]) / component;
			double second = (maximum[axis] - origin[axis]) / component;
			if (first > second) {
				double swap = first;
				first = second;
				second = swap;
			}
			entry = Math.max(entry, first);
			exit = Math.min(exit, second);
			if (entry > exit) {
				return null;
			}
		}

		if (!hasDirection || exit < 0.0D) {
			return null;
		}
		return new Point(
				origin[0] + direction[0] * entry,
				origin[1] + direction[1] * entry,
				origin[2] + direction[2] * entry);
	}

	public Point getMostFarPoint(Point p) {
		Point res = null;
		double dis = 0;
		for(Point all : getAllPoints()) {
			double disAll = p.distance(all);
			if(disAll > dis) {
				res = all;
				dis = disAll;
			}
		}
		return res;
	}
	
	public BlockChecker getBlocks(World w) {
        if (w == null) {
            throw new IllegalArgumentException("World cannot be null");
        }

        long[] xRange = getBlockRange(minX, maxX);
        long[] yRange = getBlockRange(minY, maxY);
        long[] zRange = getBlockRange(minZ, maxZ);
        long sizeX = xRange[1] - xRange[0] + 1L;
        long sizeY = yRange[1] - yRange[0] + 1L;
        long sizeZ = zRange[1] - zRange[0] + 1L;
        int volume = getBlockVolume(sizeX, sizeY, sizeZ);

        List<Block> blocks = new ArrayList<>(volume);
        for (long x = xRange[0]; x <= xRange[1]; x++) {
            for (long y = yRange[0]; y <= yRange[1]; y++) {
                for (long z = zRange[0]; z <= zRange[1]; z++) {
                    blocks.add(w.getBlockAt((int) x, (int) y, (int) z));
                }
            }
        }
        return new BlockChecker(blocks);
	}

    static long[] getBlockRange(double first, double second) {
        if (!isFiniteCoordinate(first) || !isFiniteCoordinate(second)) {
            throw new IllegalArgumentException("Bounding box coordinates must be finite and within integer range");
        }
        double minimum = Math.min(first, second);
        double maximum = Math.max(first, second);
        long from = (long) Math.floor(minimum);
        long to = minimum == maximum ? from - 1L : (long) Math.ceil(maximum) - 1L;
        return new long[] { from, to };
    }

    static int getBlockVolume(long sizeX, long sizeY, long sizeZ) {
        final long maxVolume = 65_536L;
        if (sizeX == 0L || sizeY == 0L || sizeZ == 0L) {
            return 0;
        }
        if (sizeX < 0L || sizeY < 0L || sizeZ < 0L
                || sizeX > maxVolume || sizeY > maxVolume || sizeZ > maxVolume
                || sizeX > maxVolume / sizeY
                || sizeX * sizeY > maxVolume / sizeZ) {
            throw new IllegalArgumentException("Bounding box covers too many blocks to enumerate");
        }
        return (int) (sizeX * sizeY * sizeZ);
    }

    private static boolean isFiniteCoordinate(double value) {
        return Double.isFinite(value) && value >= Integer.MIN_VALUE && value <= Integer.MAX_VALUE;
    }

	@Override
	public String toString() {
		return "BoundingBox[minX=" + fd(minX) + ",minY=" + fd(minY) + ",minZ=" + fd(minZ) + "/then/maxX=" + fd(maxX)
				+ ",maxY=" + fd(maxY) + ",maxZ=" + fd(maxZ) + "]";
	}

	/**
	 * Format double
	 * 
	 * @param d double to format
	 * @return formatted double for to string
	 */
	private String fd(double d) {
		return String.format("%.3f", d);
	}
	
	public double getWidth() {
		return maxX - minX;
	}
	
	public double getHeight() {
		return maxY - minY;
	}
	
	public double getDepth() {
		return maxZ - minZ;
	}
	
	/**
	 * Create new bounding box with moved position<br>
	 * This doesn't change the size of box, just move it
	 * 
	 * @param x move in X axis
	 * @param y move in Y axis
	 * @param z move in Z axis
	 * @return new box
	 */
	public BoundingBox move(double x, double y, double z) {
		return new BoundingBox(minX + x, minY + y, minZ + z, maxX + x, maxY + y, maxZ + z);
	}
}
