package io.github.mackle449.trimsgalore.client.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.mackle449.trimsgalore.client.PreviewViewer;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.client.model.ArmorStandArmorModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.world.entity.EquipmentSlot;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** The station 3D view's texel-to-face mapping on the real armor stand armor model (64x32 sheets). */
class TexelFacesTest {
	private static final PreviewViewer.ArmorModels MODELS = new PreviewViewer.ArmorModels(model(0.5f), model(1.0f));

	private static ArmorStandArmorModel model(float grow) {
		return new ArmorStandArmorModel(ArmorStandArmorModel.createBodyLayer(new CubeDeformation(grow)).bakeRoot());
	}

	/** The piece's parts as the outline sees them (the models are shared: use it before the next call). */
	private static ModelPart piece(EquipmentSlot slot) {
		return StationOutline.root(MODELS.get(slot));
	}

	private static List<TexelFaces.Hit> find(ModelPart root, int x, int y) {
		return TexelFaces.find(root, new PoseStack(), 64, 32, x, y);
	}

	@Test
	void chestFrontTexelIsOneFace() {
		// body box at (16, 16), 8x12x4: front face = (20, 20) 8x12
		List<TexelFaces.Hit> hits = find(piece(EquipmentSlot.CHEST), 23, 25);
		assertEquals(1, hits.size());
		TexelFaces.Hit hit = hits.getFirst();
		assertEquals("/body", hit.part());
		assertEquals(-1.0f, hit.normal().z(), 1e-5f); // the front faces -z in model space
		for (Vector3f c : hit.corners()) {
			assertEquals(-3.0f / 16, c.z(), 1e-5f); // box front -2, grown by 1
		}
	}

	@Test
	void armTexelIsOnBothArmsMirrored() {
		// arm box at (40, 16), 4x12x4: front face = (44, 20) 4x12; column 44 is the outer edge on both arms
		List<TexelFaces.Hit> hits = find(piece(EquipmentSlot.CHEST), 44, 25);
		assertEquals(Set.of("/right_arm", "/left_arm"), hits.stream().map(TexelFaces.Hit::part).collect(Collectors.toSet()));
		assertEquals(2, hits.size());
		Vector3f right = hits.stream().filter(h -> h.part().equals("/right_arm")).findFirst().orElseThrow().center();
		Vector3f left = hits.stream().filter(h -> h.part().equals("/left_arm")).findFirst().orElseThrow().center();
		assertEquals(-right.x(), left.x(), 1e-5f);
		assertEquals(right.y(), left.y(), 1e-5f);
		assertEquals(right.z(), left.z(), 1e-5f);
		// outer edge: right arm spans -9..-3 px (grown), 1.5 px per texel
		assertEquals(-8.25f / 16, right.x(), 1e-5f);
	}

	@Test
	void texelCornersFollowTheSheet() {
		TexelFaces.Hit hit = find(piece(EquipmentSlot.CHEST), 20, 20).getFirst(); // top-left texel of the body front
		Vector3f[] c = hit.corners();
		// x+1 moves along the face's width, y+1 down it (model y grows downward); 10 px over 8 texels, 14 over 12
		assertEquals(10.0f / 8 / 16, Math.abs(c[1].x() - c[0].x()), 1e-5f);
		assertEquals(14.0f / 12 / 16, c[3].y() - c[0].y(), 1e-5f);
	}

	@Test
	void bootsTexelIsOnBothLegsAndLeggingsUseTheirOwnSheet() {
		// leg box at (0, 16), 4x12x4: front = (4, 20)
		assertEquals(2, find(piece(EquipmentSlot.FEET), 5, 30).size());
		assertEquals(2, find(piece(EquipmentSlot.LEGS), 5, 30).size());
		assertEquals(1, find(piece(EquipmentSlot.LEGS), 23, 25).size()); // leggings body
		assertTrue(find(piece(EquipmentSlot.FEET), 23, 25).isEmpty()); // boots have no body
	}

	@Test
	void unusedTexelHasNoFace() {
		assertTrue(find(piece(EquipmentSlot.HEAD), 0, 0).isEmpty()); // head box top starts at u 8
		assertTrue(find(piece(EquipmentSlot.CHEST), 0, 0).isEmpty());
	}
}
