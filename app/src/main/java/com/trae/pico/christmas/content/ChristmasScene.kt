package com.trae.pico.christmas.content

import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.HoverEffectComponent
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.yield
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Christmas snow house scene built entirely from Spatial SDK primitive meshes.
 *
 * Mesh generation is native and slow on device, so [build] is suspend and yields between
 * each resource so the main thread keeps processing input while the scene assembles.
 */
class ChristmasScene {

    private class Gift(
        val entity: Entity,
        val material: UnlitMaterial,
        val wish: String,
        var opened: Boolean = false,
        var toy: Entity? = null,
        var toyHomeY: Float = 0f,
        var toyReveal: Float = 0f,
    )

    private class SnowFlake(
        val entity: Entity,
        val fallSpeed: Float,
        val swayAmplitude: Float,
        val phase: Float,
    )

    private class Resources(
        val ground: MeshResource,
        val base: MeshResource,
        val trunk: MeshResource,
        val cones: List<MeshResource>,
        val ornament: MeshResource,
        val star: MeshResource,
        val starRay: MeshResource,
        val gift: MeshResource,
        val ribbonHorizontal: MeshResource,
        val ribbonVertical: MeshResource,
        val flake: MeshResource,
        val greenMaterials: List<UnlitMaterial>,
        val snowSurface: UnlitMaterial,
        val baseMaterial: UnlitMaterial,
        val trunkMaterial: UnlitMaterial,
        val starMaterial: UnlitMaterial,
        val ribbonMaterial: UnlitMaterial,
        val flakeMaterial: UnlitMaterial,
        val accentMaterials: List<UnlitMaterial>,
    )

    private val gifts = mutableListOf<Gift>()
    private val snowFlakes = mutableListOf<SnowFlake>()
    private val ownedEntities = mutableListOf<Entity>()

    private var star: Entity? = null
    private var starBaseY = 0f
    private var elapsedSeconds = 0f
    private var lastFrameNanos = 0L

    val totalGifts: Int get() = gifts.size

    fun isGift(entity: Entity?): Boolean {
        if (entity == null) return false
        return gifts.any { it.entity.id == entity.id }
    }

    /** Opens a gift and returns its wish. Returns null when the gift was already opened. */
    fun openGift(entity: Entity?): String? {
        if (entity == null) return null
        val gift = gifts.firstOrNull { it.entity.id == entity.id } ?: return null
        if (gift.opened) return null
        gift.opened = true
        gift.material.setBaseColor(Color4(GOLD[0], GOLD[1], GOLD[2], 1f))
        gift.entity.components[TransformComponent::class.java]?.scaleBy(1.3f)
        gift.toy?.let { gift.toyReveal = 0.001f }
        return gift.wish
    }

    suspend fun build(content: SpatialViewContent) {
        val resources = createResources()
        buildGround(content, resources)
        buildTree(content, resources)
        buildGifts(content, resources)
        loadToys(content)
        buildSnow(content, resources)
    }

    fun tick() {
        val now = System.nanoTime()
        if (lastFrameNanos == 0L) {
            lastFrameNanos = now
            return
        }
        val delta = ((now - lastFrameNanos) / 1_000_000_000f).coerceAtMost(0.05f)
        lastFrameNanos = now
        elapsedSeconds += delta

        snowFlakes.forEach { flake ->
            val transform = flake.entity.components[TransformComponent::class.java] ?: return@forEach
            val position = transform.position
            var nextY = position.y - flake.fallSpeed * delta
            if (nextY < GROUND_TOP_Y) {
                nextY = SNOW_TOP_Y
            }
            val nextX = position.x +
                sin(elapsedSeconds * 1.1f + flake.phase) * flake.swayAmplitude * delta
            transform.setPosition(
                Vector3(
                    nextX.coerceIn(-SCENE_HALF_WIDTH, SCENE_HALF_WIDTH),
                    nextY,
                    position.z,
                )
            )
        }

        star?.components?.get(TransformComponent::class.java)?.let { transform ->
            val bob = sin(elapsedSeconds * 1.6f) * 0.012f
            transform.setPosition(Vector3(0f, starBaseY + bob, STAR_Z))
        }

        gifts.forEach { gift ->
            val toy = gift.toy ?: return@forEach
            if (gift.toyReveal <= 0f) return@forEach
            if (gift.toyReveal < 1f) {
                gift.toyReveal = (gift.toyReveal + delta * 1.4f).coerceAtMost(1f)
            }
            val t = gift.toyReveal
            val eased = 1f - (1f - t) * (1f - t) * (1f - t)
            val transform = toy.components[TransformComponent::class.java] ?: return@forEach
            transform.setPosition(
                Vector3(
                    transform.position.x,
                    gift.toyHomeY + TOY_RISE * eased,
                    transform.position.z,
                )
            )
            val size = TOY_SCALE * eased
            transform.setScaleVector(Vector3(size, size, size))
            transform.setEulerAngles(EulerAngles(0f, (elapsedSeconds * 55f) % 360f, 0f))
        }
    }

    fun dispose() {
        ownedEntities.forEach { entity ->
            runCatching { entity.destroy(true) }
        }
        ownedEntities.clear()
        gifts.clear()
        snowFlakes.clear()
        star = null
    }

    private suspend fun createResources(): Resources {
        val ground = MeshResource.createBox(Vector3(SCENE_WIDTH, 0.02f, SCENE_DEPTH), 0.01f)
        yield()
        val base = MeshResource.createBox(Vector3(SCENE_WIDTH, 0.16f, SCENE_DEPTH), 0.02f)
        yield()
        val trunk = MeshResource.createCylinder(0.035f, 0.10f)
        yield()
        val cones = TIER_SPECS.map { spec ->
            MeshResource.createCone(spec.radius, spec.height).also { yield() }
        }
        val ornament = MeshResource.createSphere(0.014f)
        yield()
        val star = MeshResource.createSphere(0.030f)
        yield()
        val starRay = MeshResource.createBox(Vector3(0.095f, 0.012f, 0.012f), 0.004f)
        yield()
        val gift = MeshResource.createBox(Vector3(GIFT_SIZE, GIFT_SIZE, GIFT_SIZE), 0.008f)
        yield()
        val ribbonHorizontal = MeshResource.createBox(
            Vector3(GIFT_SIZE * 1.02f, GIFT_SIZE * 0.16f, GIFT_SIZE * 0.18f),
            0.002f,
        )
        yield()
        val ribbonVertical = MeshResource.createBox(
            Vector3(GIFT_SIZE * 0.18f, GIFT_SIZE * 0.16f, GIFT_SIZE * 1.02f),
            0.002f,
        )
        yield()
        val flake = MeshResource.createSphere(0.010f)
        yield()

        val snowSurface = material(0.94f, 0.97f, 1f)
        yield()
        val baseMaterial = material(0.35f, 0.52f, 0.72f)
        yield()
        val trunkMaterial = material(0.42f, 0.27f, 0.16f)
        yield()
        val starMaterial = material(GOLD[0], GOLD[1], GOLD[2])
        yield()
        val ribbonMaterial = material(RIBBON[0], RIBBON[1], RIBBON[2])
        yield()
        val flakeMaterial = material(1f, 1f, 1f)
        yield()
        val greenMaterials = TIER_SPECS.map { spec ->
            material(spec.color[0], spec.color[1], spec.color[2]).also { yield() }
        }
        val accentMaterials = ACCENTS.map { color ->
            material(color[0], color[1], color[2]).also { yield() }
        }

        return Resources(
            ground = ground,
            base = base,
            trunk = trunk,
            cones = cones,
            ornament = ornament,
            star = star,
            starRay = starRay,
            gift = gift,
            ribbonHorizontal = ribbonHorizontal,
            ribbonVertical = ribbonVertical,
            flake = flake,
            greenMaterials = greenMaterials,
            snowSurface = snowSurface,
            baseMaterial = baseMaterial,
            trunkMaterial = trunkMaterial,
            starMaterial = starMaterial,
            ribbonMaterial = ribbonMaterial,
            flakeMaterial = flakeMaterial,
            accentMaterials = accentMaterials,
        )
    }

    private fun buildGround(content: SpatialViewContent, resources: Resources) {
        val ground = ModelEntity(resources.ground, resources.snowSurface)
        ground.components[TransformComponent::class.java]
            ?.setPosition(Vector3(0f, GROUND_TOP_Y - 0.01f, SCENE_Z))
        attach(content, ground)

        val base = ModelEntity(resources.base, resources.baseMaterial)
        base.components[TransformComponent::class.java]
            ?.setPosition(Vector3(0f, GROUND_TOP_Y - 0.10f, SCENE_Z))
        attach(content, base)
    }

    private fun buildTree(content: SpatialViewContent, resources: Resources) {
        val trunk = ModelEntity(resources.trunk, resources.trunkMaterial)
        trunk.components[TransformComponent::class.java]
            ?.setPosition(Vector3(0f, GROUND_TOP_Y + 0.05f, TREE_Z))
        attach(content, trunk)

        TIER_SPECS.forEachIndexed { index, spec ->
            val cone = ModelEntity(resources.cones[index], resources.greenMaterials[index])
            cone.components[TransformComponent::class.java]
                ?.setPosition(Vector3(0f, spec.centerY, TREE_Z))
            attach(content, cone)

            // Ornaments orbiting each tier, cycling through the accent colors.
            resources.accentMaterials.forEachIndexed { ornamentIndex, material ->
                val angle = (ornamentIndex / resources.accentMaterials.size.toFloat()) * TWO_PI +
                    spec.centerY * 9f
                val ornament = ModelEntity(resources.ornament, material)
                val radius = spec.radius * 0.72f
                ornament.components[TransformComponent::class.java]?.setPosition(
                    Vector3(
                        cos(angle) * radius,
                        spec.centerY - spec.height * 0.18f,
                        TREE_Z + sin(angle) * radius,
                    )
                )
                attach(content, ornament)
            }
        }

        // Star made from a golden sphere plus two crossed thin bars.
        val starEntity = ModelEntity(resources.star, resources.starMaterial)
        starBaseY = GROUND_TOP_Y + 0.61f
        starEntity.components[TransformComponent::class.java]
            ?.setPosition(Vector3(0f, starBaseY, STAR_Z))
        attach(content, starEntity)
        star = starEntity

        val ray = ModelEntity(resources.starRay, resources.starMaterial)
        starEntity.addChild(ray)
        val ray2 = ModelEntity(resources.starRay, resources.starMaterial)
        ray2.components[TransformComponent::class.java]
            ?.setEulerAngles(EulerAngles(0f, 0f, 90f))
        starEntity.addChild(ray2)
    }

    private fun buildGifts(content: SpatialViewContent, resources: Resources) {
        val placements = listOf(
            GiftPlacement(0.22f, 0.35f, RED),
            GiftPlacement(0.30f, 2.05f, BLUE),
            GiftPlacement(0.24f, 3.55f, PINK),
            GiftPlacement(0.31f, 4.75f, GOLD),
            GiftPlacement(0.20f, 5.60f, PURPLE),
            GiftPlacement(0.26f, 1.15f, GREEN),
        )

        placements.forEachIndexed { index, placement ->
            val x = cos(placement.angle) * placement.radius
            val zOffset = sin(placement.angle) * placement.radius
            val giftMaterial = material(placement.color[0], placement.color[1], placement.color[2])
            val gift = ModelEntity(resources.gift, giftMaterial)
            val transform = gift.components[TransformComponent::class.java]
            transform?.setPosition(
                Vector3(x, GROUND_TOP_Y + GIFT_SIZE / 2f, TREE_Z + zOffset)
            )
            transform?.setEulerAngles(EulerAngles(0f, placement.angle * 40f, 0f))

            gift.components.set(
                CollisionComponent(
                    listOf(ShapeResource.createBox(Vector3(GIFT_SIZE, GIFT_SIZE, GIFT_SIZE))),
                    PhysicsMaterialResource(),
                )
            )
            gift.components.set(InteractableComponent())
            gift.components.set(HoverEffectComponent())

            gift.addChild(ModelEntity(resources.ribbonHorizontal, resources.ribbonMaterial))
            gift.addChild(ModelEntity(resources.ribbonVertical, resources.ribbonMaterial))

            attach(content, gift)
            gifts.add(Gift(gift, giftMaterial, WISHES[index % WISHES.size]))
        }
    }

    private fun buildSnow(content: SpatialViewContent, resources: Resources) {
        val random = Random(2026)
        repeat(SNOW_COUNT) {
            val flake = ModelEntity(resources.flake, resources.flakeMaterial)
            val x = random.nextFloat() * SCENE_WIDTH - SCENE_WIDTH / 2f
            val y = random.nextFloat() * (SNOW_TOP_Y - GROUND_TOP_Y) + GROUND_TOP_Y
            val z = TREE_Z + (random.nextFloat() - 0.5f) * 0.5f
            flake.components[TransformComponent::class.java]
                ?.setPosition(Vector3(x, y, z))
            attach(content, flake)
            snowFlakes.add(
                SnowFlake(
                    entity = flake,
                    fallSpeed = 0.05f + random.nextFloat() * 0.06f,
                    swayAmplitude = 0.15f + random.nextFloat() * 0.25f,
                    phase = random.nextFloat() * TWO_PI,
                )
            )
        }
    }

    private suspend fun loadToys(content: SpatialViewContent) {
        gifts.forEachIndexed { index, gift ->
            val toy = runCatching {
                Entity.loadSuspend("asset://models/toy_${index + 1}.glb")
            }.getOrNull() ?: return@forEachIndexed
            val transform = toy.components[TransformComponent::class.java]
            val giftTransform = gift.entity.components[TransformComponent::class.java]
            val giftPosition = giftTransform?.position ?: Vector3(0f, 0f, 0f)
            transform?.setPosition(giftPosition)
            transform?.setEulerAngles(EulerAngles(0f, 0f, 0f))
            transform?.setScaleVector(Vector3(0f, 0f, 0f))
            attach(content, toy)
            gift.toy = toy
            gift.toyHomeY = giftPosition.y
            yield()
        }
    }

    private fun attach(content: SpatialViewContent, entity: Entity) {
        content.addEntity(entity)
        ownedEntities.add(entity)
    }

    private fun material(r: Float, g: Float, b: Float, a: Float = 1f): UnlitMaterial =
        UnlitMaterial.create().apply { setBaseColor(Color4(r, g, b, a)) }

    private class TierSpec(
        val radius: Float,
        val height: Float,
        val centerY: Float,
        val color: FloatArray,
    )

    private class GiftPlacement(
        val radius: Float,
        val angle: Float,
        val color: FloatArray,
    )

    private companion object {
        const val TWO_PI = 6.2831855f
        const val SCENE_WIDTH = 0.92f
        const val SCENE_DEPTH = 0.72f
        const val SCENE_Z = 0f
        const val TREE_Z = -0.05f
        const val STAR_Z = -0.02f
        const val GROUND_TOP_Y = -0.20f
        const val SNOW_TOP_Y = 0.46f
        const val SCENE_HALF_WIDTH = 0.45f
        const val TOY_SCALE = 0.115f
        const val TOY_RISE = 0.085f
        const val GIFT_SIZE = 0.075f
        const val SNOW_COUNT = 64

        val RED = floatArrayOf(0.86f, 0.16f, 0.20f)
        val GOLD = floatArrayOf(1.00f, 0.78f, 0.24f)
        val BLUE = floatArrayOf(0.24f, 0.52f, 0.92f)
        val PINK = floatArrayOf(0.95f, 0.44f, 0.62f)
        val PURPLE = floatArrayOf(0.55f, 0.38f, 0.85f)
        val GREEN = floatArrayOf(0.22f, 0.70f, 0.44f)
        val RIBBON = floatArrayOf(0.99f, 0.95f, 0.78f)

        val ACCENTS = listOf(RED, GOLD, BLUE, PINK)

        val TIER_SPECS = listOf(
            TierSpec(0.20f, 0.18f, GROUND_TOP_Y + 0.16f, floatArrayOf(0.10f, 0.38f, 0.24f)),
            TierSpec(0.165f, 0.17f, GROUND_TOP_Y + 0.28f, floatArrayOf(0.12f, 0.46f, 0.28f)),
            TierSpec(0.13f, 0.16f, GROUND_TOP_Y + 0.39f, floatArrayOf(0.14f, 0.54f, 0.32f)),
            TierSpec(0.095f, 0.15f, GROUND_TOP_Y + 0.50f, floatArrayOf(0.17f, 0.62f, 0.36f)),
        )

        val WISHES = listOf(
            "愿你今年的每个愿望，都准时送达。",
            "圣诞快乐！明年也要一起把想法做成作品。",
            "把加班的疲惫留在今年，把好运带进新的一年。",
            "有人惦记你，就是最好的圣诞礼物。",
            "雪落无声，愿你所愿皆成。",
            "拆开这一盒，是一整年的好心情。",
        )
    }
}
