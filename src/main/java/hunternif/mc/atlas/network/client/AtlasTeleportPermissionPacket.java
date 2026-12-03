package hunternif.mc.atlas.network.client;

import cpw.mods.fml.relauncher.Side;
import hunternif.mc.atlas.AntiqueAtlasMod;
import hunternif.mc.atlas.network.AbstractMessage.AbstractClientMessage;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.PacketBuffer;

public class AtlasTeleportPermissionPacket extends AbstractClientMessage<AtlasTeleportPermissionPacket> {
	private int requestId;
	private boolean allowed;

	public AtlasTeleportPermissionPacket() {}

	public AtlasTeleportPermissionPacket(int requestId, boolean allowed) {
		this.requestId = requestId;
		this.allowed = allowed;
	}

	@Override
	protected void read(PacketBuffer buffer) {
		requestId = buffer.readInt();
		allowed = buffer.readBoolean();
	}

	@Override
	protected void write(PacketBuffer buffer) {
		buffer.writeInt(requestId);
		buffer.writeBoolean(allowed);
	}

	@Override
	protected void process(EntityPlayer player, Side side) {
		AntiqueAtlasMod.proxy.updateAtlasTeleportPermission(requestId, allowed);
	}
}
