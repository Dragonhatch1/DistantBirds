package com.xyrth.distantbirds.dh;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.enums.config.EDhApiDepthDirection;
import com.seibel.distanthorizons.api.interfaces.override.rendering.IDhApiGenericObjectShaderProgram;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiRenderParam;

/**
 * Makes the depth of the distant birds comparable to that of the terrain while a shader pack is on.
 * <p>
 * Distant Horizons limits the near clip plane of its own projection to 7.5 blocks, and draws custom objects with that.
 * Angelica draws the terrain for shader packs without the limit. That makes terrain seem nearer than the birds even
 * when it is well behind them, so they were only visible against the sky.
 */
final class ShaderDepth {

    private ShaderDepth() {}

    /** Whether a shader pack that supports Distant Horizons draws the custom objects. */
    static boolean isPackDrawing() {
        IDhApiGenericObjectShaderProgram program = DhApi.overrides.get(IDhApiGenericObjectShaderProgram.class);
        return program != null && program.overrideThisFrame();
    }

    /**
     * Gives the projection the clip planes that Angelica used for the terrain. Called for each bird before it is drawn.
     * Distant Horizons shares this projection between all custom objects, and calculates it again for the next pass.
     */
    static void matchTerrain(DhApiRenderParam param) {
        // Without a pack that supports Distant Horizons, the terrain has the limit as well.
        if (!isPackDrawing() || param.renderDefinition.getDepthDirection() != EDhApiDepthDirection.FORWARD_Z) {
            return;
        }
        float near = param.nearClipPlane;
        float far = param.farClipPlane;
        param.dhProjectionMatrix.m22 = (far + near) / (near - far);
        param.dhProjectionMatrix.m23 = 2 * far * near / (near - far);
    }
}
