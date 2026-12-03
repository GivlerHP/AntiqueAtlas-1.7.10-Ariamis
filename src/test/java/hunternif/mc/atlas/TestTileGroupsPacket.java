package hunternif.mc.atlas;

import static org.junit.Assert.*;
import java.util.ArrayList;
import hunternif.mc.atlas.core.Tile;
import hunternif.mc.atlas.core.TileGroup;
import hunternif.mc.atlas.core.AtlasData;
import hunternif.mc.atlas.core.DimensionData;
import hunternif.mc.atlas.network.client.TileGroupsPacket;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;

public class TestTileGroupsPacket {
	@Test
	public void reconnectSnapshotIncludesTilesDiscoveredWhileAway() {
		AtlasData server = new AtlasData("shared");
		server.setTile(-7, -32, -16, new Tile(4));
		NBTTagCompound previousSave = new NBTTagCompound();
		server.writeToNBT(previousSave);
		server.setTile(-7, -31, -16, new Tile(-200));
		server.setTile(-7, 16, 16, new Tile(4096));
		NBTTagCompound currentSave = new NBTTagCompound();
		server.writeToNBT(currentSave);

		AtlasData returningClient = new AtlasData("shared");
		returningClient.readFromNBT(previousSave);
		DimensionData clientDimension = returningClient.getDimensionData(-7);
		assertNull(clientDimension.getTile(-31, -16));

		AtlasData reloadedServer = new AtlasData("shared");
		reloadedServer.readFromNBT(currentSave);
		ArrayList<TileGroup> snapshot = new ArrayList<>();
		for (int origin : new int[]{-32, 16}) {
			int z = origin < 0 ? -16 : 16;
			TileGroup group = new TileGroup(origin, z);
			for (int dx = 0; dx < 16; dx++) {
				for (int dz = 0; dz < 16; dz++) {
					group.setTile(origin + dx, z + dz, reloadedServer.getDimensionData(-7).getTile(origin + dx, z + dz));
				}
			}
			snapshot.add(group);
		}
		ByteBuf buffer = Unpooled.buffer();
		try {
			new TileGroupsPacket(snapshot, 42, -7).toBytes(buffer);
			TileGroupsPacket decoded = new TileGroupsPacket();
			decoded.fromBytes(buffer);
			for (TileGroup group : decoded.tileGroups) clientDimension.putTileGroup(group);
			assertEquals(reloadedServer, returningClient);
			assertEquals(-200, clientDimension.getTile(-31, -16).biomeID);
			assertEquals(4096, clientDimension.getTile(16, 16).biomeID);
		} finally {
			buffer.release();
		}
	}

	@Test
	public void roundTripsSparseAndFullGroupsWithinPacketBudget() {
		ArrayList<TileGroup> groups = new ArrayList<>();
		groups.add(new TileGroup(-32, -16));
		for (int i = 1; i < TileGroupsPacket.TILE_GROUPS_PER_PACKET; i++) {
			TileGroup group = new TileGroup(i * 16, -16);
			for (int x = 0; x < 16; x++) {
				for (int z = 0; z < 16; z++) {
					group.setTile(i * 16 + x, z - 16, new Tile((x + z) % 2 == 0 ? -200 : 4096));
				}
			}
			groups.add(group);
		}
		ByteBuf buffer = Unpooled.buffer();
		try {
			new TileGroupsPacket(groups, 42, -7).toBytes(buffer);
			assertTrue(buffer.readableBytes() < 32767);
			TileGroupsPacket decoded = new TileGroupsPacket();
			decoded.fromBytes(buffer);
			assertEquals(42, decoded.atlasID);
			assertEquals(-7, decoded.dimension);
			assertEquals(groups, decoded.tileGroups);
			assertFalse(buffer.isReadable());
		} finally {
			buffer.release();
		}
	}
}
