package com.exodidio.tune.ui.vr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.annotation.MainThread
import androidx.compose.ui.graphics.Color
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.EnvironmentLightingSettingsComponent
import com.pico.spatial.core.ecs.ImageBasedLightSource
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.PointLightComponent
import com.pico.spatial.core.ecs.StageEnvironmentLightingComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MaterialCullingMode
import com.pico.spatial.core.ecs.resource.MaterialTextureParameter
import com.pico.spatial.core.ecs.resource.MaterialTextureSampler
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.ecs.resource.SamplerWrapMode
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal const val ImmersiveVrStageId = "ImmersiveVrStage"
internal const val MainWindowContainerId = "TroveMain"
internal const val VrControlsAttachmentId = "vr_controls"
internal const val VrLyricsAttachmentId = "vr_lyrics"

internal const val VrStageDistanceMeters = 25.5f
internal const val VrStageCenterHeightMeters = 9.15f
internal const val VrCoverWorldSizeMeters = 10.8f
internal const val VrCoverOffsetXMeters = -7.2f
internal const val VrLyricsOffsetXMeters = 7.5f

internal fun computeVrLyricsAttachmentScale(
    panelBaseHeightMeters: Float,
    targetWorldHeightMeters: Float = VrCoverWorldSizeMeters,
): Float {
    val safeBase = panelBaseHeightMeters.coerceAtLeast(0.05f)
    return (targetWorldHeightMeters / safeBase).coerceIn(1f, 36f)
}

/**
 * Code-owned ECS scene rig for the immersive VR playback stage:
 * - Dim virtual horizon sky dome + subtle ambient IBL
 * - Wide white satin-matte PBR floor brightly lit by cover & lyrics radiance pools
 * - Distant (3x distance & 3x scale) floating album cover (left) + live 3D Compose lyrics AttachmentPanel (right)
 * - Downward-angled nearby Compose control deck placed directly beneath eye line
 */
internal class VrStageSceneRig private constructor(
    private val sceneRootEntity: Entity,
    private val lightingEntity: Entity,
    private val skyDomeEntity: Entity,
    private val groundEntity: Entity,
    private val distantStageEntity: Entity,
    private val artworkEntity: Entity,
    private val stageLightEntity: Entity,
    private val clampedSampler: MaterialTextureSampler,
    private val skyDomeMesh: MeshResource,
    private val groundMesh: MeshResource,
    private val artworkMesh: MeshResource,
    private val skyDomeMaterial: UnlitMaterial,
    private val groundMaterial: PhysicallyBasedMaterial,
    private val artworkMaterial: UnlitMaterial,
    private var skyTexture: TextureResource,
    private var groundTexture: TextureResource,
    private var artworkTexture: TextureResource,
) {
    @Volatile
    private var destroyed = false
    private var boundControlsEntity: Entity? = null
    private var boundLyricsEntity: Entity? = null
    private var boundLyricsScale: Float = Float.NaN

    @MainThread
    fun bindControlsAttachment(
        content: SpatialViewContent,
        controlsEntity: Entity?,
    ) {
        if (destroyed || controlsEntity == null) return
        if (boundControlsEntity === controlsEntity) return
        boundControlsEntity = controlsEntity
        if (!content.entities.contains(controlsEntity)) {
            controlsEntity.setName("VrControlsPanel")
            content.addEntity(controlsEntity)
        }
        controlsEntity.components[TransformComponent::class.java]?.apply {
            // Directly below/ahead of seated/standing head: look down comfortably to operate controls.
            position = Vector3(0f, 0.72f, -0.78f)
            eulerAngles = EulerAngles(pitch = -42f, yaw = 0f, roll = 0f)
            scaleVector = Vector3.ONE
        }
    }

    @MainThread
    fun bindLyricsAttachment(
        content: SpatialViewContent,
        lyricsEntity: Entity?,
        lyricsWorldScale: Float,
    ) {
        if (destroyed || lyricsEntity == null) return
        val safeScale = lyricsWorldScale.coerceIn(1f, 36f)
        if (boundLyricsEntity === lyricsEntity && kotlin.math.abs(boundLyricsScale - safeScale) <= 0.001f) {
            return
        }
        if (boundLyricsEntity !== lyricsEntity) {
            boundLyricsEntity = lyricsEntity
            if (!content.entities.contains(lyricsEntity)) {
                lyricsEntity.setName("VrLyricsPanel")
                content.addEntity(lyricsEntity)
            }
        }
        boundLyricsScale = safeScale
        lyricsEntity.components[TransformComponent::class.java]?.apply {
            position = Vector3(VrLyricsOffsetXMeters, VrStageCenterHeightMeters, -VrStageDistanceMeters)
            eulerAngles = EulerAngles(pitch = 0f, yaw = -10f, roll = 0f)
            // Uniform XYZ scale preserves proportional 3D Z-depth lift at 3x viewing distance.
            scaleVector = Vector3(safeScale, safeScale, safeScale)
        }
    }

    suspend fun updateArtworkTexture(bitmap: Bitmap, dominantColor: Color) {
        if (destroyed) return
        val nextTexture = withContext(Dispatchers.Default) {
            TextureResource.create(ensureSupportedTextureBitmap(bitmap))
        }
        withContext(Dispatchers.Main.immediate) {
            if (destroyed) {
                runCatching { nextTexture.close() }
                return@withContext
            }
            val previous = artworkTexture
            val param = MaterialTextureParameter(nextTexture, clampedSampler)
            artworkMaterial.setBaseColorTextureParameter(param)
            artworkTexture = nextTexture
            if (previous !== nextTexture) {
                runCatching { previous.close() }
            }
            updateStageLightColors(dominantColor)
        }
    }

    @MainThread
    fun updateStageLightColors(dominantColor: Color) {
        if (destroyed) return
        stageLightEntity.components[PointLightComponent::class.java]?.color =
            blendColorWithWhite(dominantColor, whiteWeight = 0.45f)
    }

    @MainThread
    fun destroy(content: SpatialViewContent? = null) {
        if (destroyed) return
        destroyed = true
        boundControlsEntity = null
        boundLyricsEntity = null
        runCatching { content?.removeEntity(sceneRootEntity) }
        listOf(
            artworkEntity,
            stageLightEntity,
            distantStageEntity,
            groundEntity,
            skyDomeEntity,
            lightingEntity,
            sceneRootEntity,
        ).forEach { entity -> runCatching { entity.destroy() } }
        listOf(
            artworkTexture,
            groundTexture,
            skyTexture,
        ).forEach { texture -> runCatching { texture.close() } }
        listOf(
            skyDomeMaterial,
            groundMaterial,
            artworkMaterial,
        ).forEach { material -> runCatching { material.close() } }
        listOf(
            skyDomeMesh,
            groundMesh,
            artworkMesh,
        ).forEach { mesh -> runCatching { mesh.close() } }
    }

    companion object {
        suspend fun createAndAttach(
            content: SpatialViewContent,
            initialCoverBitmap: Bitmap?,
            initialDominantColor: Color,
        ): VrStageSceneRig {
            val skyBitmap = withContext(Dispatchers.Default) { createVrHorizonBitmap() }
            val floorBitmap = withContext(Dispatchers.Default) { createVrFloorRadianceBitmap() }
            val fallbackCover = withContext(Dispatchers.Default) {
                createVrPlaceholderCoverBitmap(androidColorInt(initialDominantColor))
            }
            val coverUpload = withContext(Dispatchers.Default) {
                initialCoverBitmap?.let { ensureSupportedTextureBitmap(it) } ?: fallbackCover
            }
            val skyTex = withContext(Dispatchers.Default) { TextureResource.create(skyBitmap) }
            val groundTex = withContext(Dispatchers.Default) { TextureResource.create(floorBitmap) }
            val coverTex = withContext(Dispatchers.Default) { TextureResource.create(coverUpload) }
            if (!skyBitmap.isRecycled) skyBitmap.recycle()
            if (!floorBitmap.isRecycled) floorBitmap.recycle()
            if (coverUpload !== fallbackCover && !coverUpload.isRecycled) coverUpload.recycle()
            if (!fallbackCover.isRecycled) fallbackCover.recycle()

            return withContext(Dispatchers.Main.immediate) {
                val clampedSampler = MaterialTextureSampler().apply {
                    sWrapMode = SamplerWrapMode.CLAMP_TO_EDGE
                    tWrapMode = SamplerWrapMode.CLAMP_TO_EDGE
                }

                val skyDomeMesh = MeshResource.createSphere(96f)
                val groundMesh = MeshResource.createPlane(140f, 140f)
                val artworkMesh = MeshResource.createPlane(
                    VrCoverWorldSizeMeters,
                    VrCoverWorldSizeMeters,
                    0.72f,
                )

                val skyDomeMaterial = UnlitMaterial.create(BlendingMode.OPAQUE).apply {
                    setCullingMode(MaterialCullingMode.FRONT)
                    setApplyToneMapping(false)
                    setBaseColorTextureParameter(MaterialTextureParameter(skyTex, clampedSampler))
                }

                val groundMaterial = PhysicallyBasedMaterial.create(BlendingMode.OPAQUE).apply {
                    setBaseColor(Color4(1f, 1f, 1f, 1f))
                    setBaseColorTextureParameter(MaterialTextureParameter(groundTex, clampedSampler))
                    setRoughness(0.72f)
                    setMetallic(0.0f)
                }

                val artworkMaterial = UnlitMaterial.create(BlendingMode.OPAQUE).apply {
                    setApplyToneMapping(false)
                    setBaseColor(Color4(1f, 1f, 1f, 1f))
                    setBaseColorTextureParameter(MaterialTextureParameter(coverTex, clampedSampler))
                }

                val sceneRootEntity = Entity().apply {
                    setName("VrStageSceneRoot")
                }

                val lightingEntity = Entity().apply {
                    setName("VrStageLighting")
                    components.set(StageEnvironmentLightingComponent(ImageBasedLightSource.None, 0f))
                    components.set(EnvironmentLightingSettingsComponent(0.065f))
                }
                lightingEntity.setParent(sceneRootEntity)

                val skyDomeEntity = Entity().apply {
                    setName("VrHorizonSkyDome")
                    components.set(ModelComponent(skyDomeMesh, skyDomeMaterial))
                    components[TransformComponent::class.java]?.apply {
                        position = Vector3(0f, 0f, 0f)
                    }
                }
                skyDomeEntity.setParent(sceneRootEntity)

                val groundEntity = Entity().apply {
                    setName("VrWhiteGroundPlane")
                    components.set(ModelComponent(groundMesh, groundMaterial))
                    components[TransformComponent::class.java]?.apply {
                        position = Vector3(0f, 0f, 0f)
                        eulerAngles = EulerAngles(pitch = -90f, yaw = 0f, roll = 0f)
                    }
                }
                groundEntity.setParent(sceneRootEntity)

                val distantStageEntity = Entity().apply {
                    setName("VrDistantStage")
                    components[TransformComponent::class.java]?.apply {
                        position = Vector3(0f, VrStageCenterHeightMeters, -VrStageDistanceMeters)
                    }
                }
                distantStageEntity.setParent(sceneRootEntity)

                val artworkEntity = Entity().apply {
                    setName("VrArtworkPlane")
                    components.set(ModelComponent(artworkMesh, artworkMaterial))
                    components[TransformComponent::class.java]?.apply {
                        position = Vector3(VrCoverOffsetXMeters, 0f, 0f)
                        eulerAngles = EulerAngles(pitch = 0f, yaw = 10f, roll = 0f)
                    }
                }
                artworkEntity.setParent(distantStageEntity)

                // Single focused dynamic point light paired with the baked dual-pool floor texture
                // keeps fragment shader load at 1/3 while illuminating the white ground cleanly.
                val stageLightEntity = Entity().apply {
                    setName("VrStagePointLight")
                    components.set(
                        PointLightComponent(
                            color = blendColorWithWhite(initialDominantColor, whiteWeight = 0.45f),
                            intensity = 340_000f,
                            attenuationRadius = 48f,
                        ),
                    )
                    components[TransformComponent::class.java]?.apply {
                        position = Vector3(0f, 3.2f, -20.5f)
                    }
                }
                stageLightEntity.setParent(sceneRootEntity)

                content.addEntity(sceneRootEntity)

                VrStageSceneRig(
                    sceneRootEntity = sceneRootEntity,
                    lightingEntity = lightingEntity,
                    skyDomeEntity = skyDomeEntity,
                    groundEntity = groundEntity,
                    distantStageEntity = distantStageEntity,
                    artworkEntity = artworkEntity,
                    stageLightEntity = stageLightEntity,
                    clampedSampler = clampedSampler,
                    skyDomeMesh = skyDomeMesh,
                    groundMesh = groundMesh,
                    artworkMesh = artworkMesh,
                    skyDomeMaterial = skyDomeMaterial,
                    groundMaterial = groundMaterial,
                    artworkMaterial = artworkMaterial,
                    skyTexture = skyTex,
                    groundTexture = groundTex,
                    artworkTexture = coverTex,
                )
            }
        }
    }
}

internal fun createVrFloorRadianceBitmap(): Bitmap {
    val size = 512
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(0xFF1A1F2B.toInt())
    val washPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            size * 0.50f,
            size * 0.36f,
            size * 0.42f,
            intArrayOf(0xFFFDFEFF.toInt(), 0xFFD9E1EE.toInt(), 0xFF394154.toInt(), 0xFF1A1F2B.toInt()),
            floatArrayOf(0f, 0.38f, 0.72f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), washPaint)
    val coverPoolPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            size * 0.44f,
            size * 0.32f,
            size * 0.22f,
            intArrayOf(0xAAFFFFFF.toInt(), 0x00FFFFFF),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), coverPoolPaint)
    val lyricsPoolPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            size * 0.56f,
            size * 0.32f,
            size * 0.22f,
            intArrayOf(0xAAFFFFFF.toInt(), 0x00FFFFFF),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), lyricsPoolPaint)
    return bitmap
}

internal fun createVrHorizonBitmap(): Bitmap {
    val size = 512
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f,
            0f,
            0f,
            size.toFloat(),
            intArrayOf(
                0xFF010103.toInt(), // zenith deep void
                0xFF030408.toInt(),
                0xFF090C14.toInt(),
                0xFF131826.toInt(), // subtle dark twilight horizon band
                0xFF070910.toInt(), // below horizon
                0xFF020204.toInt(),
            ),
            floatArrayOf(0f, 0.34f, 0.45f, 0.50f, 0.56f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
    return bitmap
}

internal fun createVrPlaceholderCoverBitmap(accentArgb: Int): Bitmap {
    val size = 512
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val r = AndroidColor.red(accentArgb)
    val g = AndroidColor.green(accentArgb)
    val b = AndroidColor.blue(accentArgb)
    val top = AndroidColor.rgb(
        (r * 0.45f).toInt().coerceIn(18, 180),
        (g * 0.45f).toInt().coerceIn(18, 180),
        (b * 0.45f).toInt().coerceIn(24, 200),
    )
    val bottom = AndroidColor.rgb(
        (r * 0.16f).toInt().coerceIn(10, 80),
        (g * 0.16f).toInt().coerceIn(10, 80),
        (b * 0.16f).toInt().coerceIn(14, 96),
    )
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), top, bottom, Shader.TileMode.CLAMP)
    }
    canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)
    val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x55FFFFFF
        style = Paint.Style.STROKE
        strokeWidth = 10f
    }
    canvas.drawCircle(size * 0.5f, size * 0.5f, size * 0.22f, notePaint)
    canvas.drawCircle(size * 0.5f, size * 0.5f, size * 0.055f, notePaint)
    return bitmap
}

private fun ensureSupportedTextureBitmap(source: Bitmap): Bitmap {
    if (source.config == Bitmap.Config.ARGB_8888 || source.config == Bitmap.Config.RGBA_F16) {
        return source.copy(source.config ?: Bitmap.Config.ARGB_8888, false)
    }
    return source.copy(Bitmap.Config.ARGB_8888, false)
}

private fun blendColorWithWhite(color: Color, whiteWeight: Float): Color4 {
    val safe = if (color == Color.Transparent) Color(0xFFD8E4FF) else color
    val inv = 1f - whiteWeight
    return Color4(
        (safe.red * inv + whiteWeight).coerceIn(0f, 1f),
        (safe.green * inv + whiteWeight).coerceIn(0f, 1f),
        (safe.blue * inv + whiteWeight).coerceIn(0f, 1f),
        1f,
    )
}

private fun androidColorInt(color: Color): Int {
    val safe = if (color == Color.Transparent) Color(0xFF5D76B8) else color
    return AndroidColor.argb(
        255,
        (safe.red * 255f).toInt().coerceIn(0, 255),
        (safe.green * 255f).toInt().coerceIn(0, 255),
        (safe.blue * 255f).toInt().coerceIn(0, 255),
    )
}
