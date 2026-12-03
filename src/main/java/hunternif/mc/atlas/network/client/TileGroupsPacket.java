package hunternif.mc.atlas.network.client;

import java.io.IOException;
import java.util.ArrayList;

import cpw.mods.fml.relauncher.Side;
import hunternif.mc.atlas.AntiqueAtlasMod;
import hunternif.mc.atlas.core.AtlasData;
import hunternif.mc.atlas.core.DimensionData;
import hunternif.mc.atlas.core.Tile;
import hunternif.mc.atlas.core.TileGroup;
import hunternif.mc.atlas.network.AbstractMessage.AbstractClientMessage;
import hunternif.mc.atlas.util.Rect;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.PacketBuffer;

public class TileGroupsPacket extends AbstractClientMessage<TileGroupsPacket> {

	public int atlasID, dimension;
	public ArrayList<TileGroup> tileGroups;

	public static final int TILE_GROUPS_PER_PACKET = 24;
	private static final int TILE_COUNT = TileGroup.CHUNK_STEP * TileGroup.CHUNK_STEP;
	
	public TileGroupsPacket(){
		tileGroups = new ArrayList<TileGroup>();
	}
	
	public TileGroupsPacket(ArrayList<TileGroup> tileGroups, int atlasID, int dimension) {
		this.tileGroups = tileGroups;
		this.atlasID = atlasID;
		this.dimension = dimension;
	}

	@Override
	protected void read(PacketBuffer buffer) throws IOException {
		atlasID = buffer.readVarIntFromBuffer();
		dimension = buffer.readVarIntFromBuffer();
		int length = buffer.readVarIntFromBuffer();
		if (length < 0 || length > TILE_GROUPS_PER_PACKET) throw new IOException("Invalid atlas group count");
		tileGroups = new ArrayList<TileGroup>(length);
		for (int i = 0; i < length; i++) {
			int x = buffer.readInt(), z = buffer.readInt();
			TileGroup group = new TileGroup(x, z);
			int index = 0;
			while (index < TILE_COUNT) {
				int run = buffer.readUnsignedByte() + 1;
				int biome = buffer.readInt();
				if (run > TILE_COUNT - index) throw new IOException("Atlas tile run extends beyond its group");
				int end = index + run;
				if (biome == -1) {
					index = end;
					continue;
				}
				while (index < end) {
					group.setTile(x + index % TileGroup.CHUNK_STEP, z + index / TileGroup.CHUNK_STEP, new Tile(biome));
					index++;
				}
			}
			tileGroups.add(group);
		}
	}

	@Override
	protected void write(PacketBuffer buffer) throws IOException {
		buffer.writeVarIntToBuffer(atlasID);
		buffer.writeVarIntToBuffer(dimension);
		buffer.writeVarIntToBuffer(tileGroups.size());
		for (TileGroup group : tileGroups) {
			Rect scope = group.getScope();
			buffer.writeInt(scope.minX);
			buffer.writeInt(scope.minY);
			int biome = biomeAt(group, scope, 0);
			int run = 1;
			for (int index = 1; index < TILE_COUNT; index++) {
				int next = biomeAt(group, scope, index);
				if (next == biome) {
					run++;
				} else {
					buffer.writeByte(run - 1);
					buffer.writeInt(biome);
					biome = next;
					run = 1;
				}
			}
			buffer.writeByte(run - 1);
			buffer.writeInt(biome);
		}
	}

	private static int biomeAt(TileGroup group, Rect scope, int index) {
		Tile tile = group.getTile(scope.minX + index % TileGroup.CHUNK_STEP, scope.minY + index / TileGroup.CHUNK_STEP);
		return tile == null ? -1 : tile.biomeID;
	}

	@Override
	protected void process(EntityPlayer player, Side side) {
		AtlasData atlasData = AntiqueAtlasMod.atlasData.getAtlasData(atlasID, player.worldObj);
		DimensionData dimData = atlasData.getDimensionData(dimension);
		for (TileGroup t : tileGroups) {
			dimData.putTileGroup(t);
		}
	}
}
