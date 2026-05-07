package com.moovpark.moovparkbackend.models.enums;

/**
 * Mode render cho map cua tenant (COMPLEX).
 *
 * WHY co enum thay vi boolean isCustomMap?
 *   -> Phase 1 hien tai chi co IMAGE_2D vs SCENE_3D_AUTO. Nhung roadmap:
 *      - SCENE_3D_AI (Phase 3): AI parse 2D map -> JSON layout -> render 3D.
 *      - SCENE_3D_CUSTOM: partner upload .glb (xa).
 *      Enum mo rong duoc ma khong break schema. Boolean se phai migrate khi
 *      them mode thu 3.
 */
public enum MapRenderMode {
    /**
     * Partner da upload anh map 2D + dat pin thu cong.
     * FE render bang FlagshipMap2D (img + absolute-positioned pins).
     */
    IMAGE_2D,

    /**
     * Default cho COMPLEX moi: scene 3D auto-generated (FlagshipMap3DScene)
     * voi archetype theo idx % 4. Khong can data tu BE.
     */
    SCENE_3D_AUTO,

    /**
     * Partner chu dong opt-out — khong hien section map. FE render fallback
     * "Coming soon" hoac an section.
     */
    NONE
}
