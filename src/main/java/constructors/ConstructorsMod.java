package constructors;

import constructors.container.TerraformerContainer;
import constructors.container.BuilderContainer;
import constructors.drawables.ConstructorTileDrawable;
import constructors.form.BuilderContainerForm;
import constructors.form.TerraformerContainerForm;
import constructors.item.BuilderItem;
import constructors.item.TerraformerItem;
import necesse.engine.input.Control;
import necesse.engine.input.InputID;
import necesse.engine.localization.message.LocalMessage;
import necesse.engine.modLoader.annotations.ModEntry;
import necesse.engine.registries.ContainerRegistry;
import necesse.engine.registries.ItemRegistry;
import necesse.gfx.gameTexture.GameTexture;

@ModEntry
public class ConstructorsMod {
		
	public static int TERRAFORMER_CONTAINER;
	public static int BUILDER_CONTAINER;
	public static int TERRAFORMER_ITEM;
	public static int BUILDER_ITEM;

    public void init() {
    	
    	TERRAFORMER_CONTAINER = ContainerRegistry.registerContainer((client, uniqueSeed, content) -> {
			return new TerraformerContainerForm(client,					
					new TerraformerContainer(client.getClient(), uniqueSeed, content));	
		}, (client, uniqueSeed, content, serverObject) -> {
			return new TerraformerContainer(client, uniqueSeed, content);
		});
    	
    	BUILDER_CONTAINER = ContainerRegistry.registerContainer((client, uniqueSeed, content) -> {
			return new BuilderContainerForm(client,					
					new BuilderContainer(client.getClient(), uniqueSeed, content));	
		}, (client, uniqueSeed, content, serverObject) -> {
			return new BuilderContainer(client, uniqueSeed, content);
		});
         
    	TERRAFORMER_ITEM = ItemRegistry.registerItem("terraformer", new TerraformerItem(), 5000, true);
    	BUILDER_ITEM = ItemRegistry.registerItem("builder", new BuilderItem(), 5000, true);

    	necesse.engine.registries.PacketRegistry.registerPacket(constructors.packet.PacketConstructorSize.class);
    	
    	Control.addModControl(new ShapeSizeControl(InputID.KEY_PERIOD, "terraformersizeup", new LocalMessage("terraformer", "terraformercontrolsizeup"), 1));
    	Control.addModControl(new ShapeSizeControl(InputID.KEY_COMMA, "terraformersizedown", new LocalMessage("terraformer", "terraformercontrolsizedown"), -1));
    }

    public void initResources() {
    	ConstructorTileDrawable.highlightTexture = GameTexture.fromFile("tiles/tile_highlight");
    }

    public void postInit() {
    }
}
