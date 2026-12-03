package hunternif.mc.atlas.network.server;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.relauncher.Side;
import hunternif.mc.atlas.item.ItemAtlas;
import hunternif.mc.atlas.network.AbstractMessage.AbstractServerMessage;
import hunternif.mc.atlas.network.PacketDispatcher;
import hunternif.mc.atlas.network.client.AtlasTeleportPermissionPacket;
import hunternif.mc.atlas.util.Log;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.network.PacketBuffer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class AtlasTeleportPacket extends AbstractServerMessage<AtlasTeleportPacket> {
	private static final int WORLD_LIMIT = 30000000;
	// SimpleImpl may call handlers off-thread in 1.7.10. Keep at most one request per connection.
	private static final Map<EntityPlayerMP, AtlasTeleportPacket> PENDING = new ConcurrentHashMap<>();

	private int requestId;
	private int atlasId;
	private int dimension;
	private int x;
	private int z;
	private boolean teleport;

	public AtlasTeleportPacket() {}

	public AtlasTeleportPacket(int requestId, int atlasId, int dimension, int x, int z, boolean teleport) {
		this.requestId = requestId;
		this.atlasId = atlasId;
		this.dimension = dimension;
		this.x = x;
		this.z = z;
		this.teleport = teleport;
	}

	@Override
	protected void read(PacketBuffer buffer) {
		requestId = buffer.readInt();
		atlasId = buffer.readInt();
		dimension = buffer.readInt();
		x = buffer.readInt();
		z = buffer.readInt();
		teleport = buffer.readBoolean();
	}

	@Override
	protected void write(PacketBuffer buffer) {
		buffer.writeInt(requestId);
		buffer.writeInt(atlasId);
		buffer.writeInt(dimension);
		buffer.writeInt(x);
		buffer.writeInt(z);
		buffer.writeBoolean(teleport);
	}

	@Override
	protected void process(EntityPlayer player, Side side) {
		if (player instanceof EntityPlayerMP) PENDING.put((EntityPlayerMP) player, this);
	}

	public static void processPending() {
		for (Map.Entry<EntityPlayerMP, AtlasTeleportPacket> entry : PENDING.entrySet()) {
			EntityPlayerMP player = entry.getKey();
			if (PENDING.remove(player, entry.getValue()) && MinecraftServer.getServer().getConfigurationManager().playerEntityList.contains(player)) {
				entry.getValue().handle(player);
			}
		}
	}

	private void handle(EntityPlayerMP player) {
		boolean allowed = player.canCommandSenderUseCommand(2, "tp")
				&& player.dimension == dimension
				&& x >= -WORLD_LIMIT && x < WORLD_LIMIT
				&& z >= -WORLD_LIMIT && z < WORLD_LIMIT
				&& ItemAtlas.playerHasAtlas(player, atlasId);
		if (!teleport) {
			PacketDispatcher.sendTo(new AtlasTeleportPermissionPacket(requestId, allowed), player);
			return;
		}
		if (!allowed || !player.isEntityAlive()) return;

		WorldServer world = player.getServerForPlayer();
		world.getChunkProvider().loadChunk(x >> 4, z >> 4);
		double centerX = x + 0.5;
		double centerZ = z + 0.5;
		double landingY = findLandingY(world, player, centerX, centerZ);
		if (Double.isNaN(landingY)) {
			player.addChatMessage(new ChatComponentTranslation("gui.antiqueatlas.teleport.no_destination"));
			return;
		}
		if (player.ridingEntity != null) player.mountEntity(null);
		player.setPositionAndUpdate(centerX, landingY, centerZ);
		player.fallDistance = 0;
	}

	private double findLandingY(WorldServer world, EntityPlayerMP player, double centerX, double centerZ) {
		int minY = minimumY(world);
		int maxY = world.getActualHeight();
		boolean surfaceOnly = !world.provider.hasNoSky;
		AxisAlignedBB playerBox = player.boundingBox.getOffsetBoundingBox(
				centerX - player.posX, 0, centerZ - player.posZ);
		List<AxisAlignedBB> support = new ArrayList<>();
		for (int y = maxY - 1; y >= minY; y--) {
			Block block = world.getBlock(x, y, z);
			if (surfaceOnly && block.getMaterial().isLiquid()) break;
			if (world.isAirBlock(x, y, z)) continue;

			// Test the collision shape under the player's feet, including slabs and snow layers.
			support.clear();
			block.addCollisionBoxesToList(world, x, y, z, AxisAlignedBB.getBoundingBox(
					playerBox.minX, y, playerBox.minZ, playerBox.maxX, y + 2, playerBox.maxZ), support, player);
			if (support.isEmpty()) continue;

			double top = y;
			for (AxisAlignedBB box : support) top = Math.max(top, box.maxY);
			AxisAlignedBB destination = playerBox.getOffsetBoundingBox(0, top - playerBox.minY, 0);
			if (block != Blocks.cactus && !block.isBurning(world, x, y, z)
					&& (surfaceOnly ? world.canBlockSeeTheSky(x, MathHelper.ceiling_double_int(top), z)
							: destination.maxY <= maxY)
					&& !isBurning(world, destination)
					&& !world.isAnyLiquid(destination)
					&& world.getCollidingBoundingBoxes(player, destination).isEmpty()) {
				return top;
			}
			// In skylit dimensions, never fall back to a cave under an unsafe surface.
			if (surfaceOnly) break;
		}
		return Double.NaN;
	}

	private boolean isBurning(World world, AxisAlignedBB destination) {
		int top = MathHelper.ceiling_double_int(destination.maxY);
		for (int y = MathHelper.floor_double(destination.minY); y < top; y++) {
			Block block = world.getBlock(x, y, z);
			if (block == Blocks.fire || block.isBurning(world, x, y, z)) return true;
		}
		return false;
	}

	private static int minimumY(World world) {
		if (!Loader.isModLoaded("caveabyss")) return 0;
		try {
			Method getMinY = Class.forName("ru.givler.caveabyss.api.CaveAbyssAPI").getMethod("getMinY", World.class);
			return (Integer) getMinY.invoke(null, world);
		} catch (ReflectiveOperationException e) {
			Log.warn("Could not read CaveAbyss minimum world height: %s", e.toString());
			return 0;
		}
	}
}
