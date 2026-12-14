using UnityEngine;
using UnityEngine.UI;

/// <summary>
/// Builds the whole "Christmas Snow House" experience at runtime so the project
/// has no binary scene dependencies and runs the same on PICO and Meta Quest 3
/// through OpenXR.
/// </summary>
public class ChristmasWorld : MonoBehaviour
{
    public Camera EyeCamera { get; private set; }
    public HudController Hud { get; private set; }

    private static readonly Color Red = new Color(0.86f, 0.16f, 0.20f);
    private static readonly Color Gold = new Color(1f, 0.78f, 0.24f);
    private static readonly Color Blue = new Color(0.24f, 0.52f, 0.92f);
    private static readonly Color Pink = new Color(0.95f, 0.44f, 0.62f);
    private static readonly Color Purple = new Color(0.55f, 0.38f, 0.85f);
    private static readonly Color Green = new Color(0.22f, 0.70f, 0.44f);
    private static readonly Color Ribbon = new Color(0.99f, 0.95f, 0.78f);

    private static readonly string[] Wishes =
    {
        "愿你今年的每个愿望，都准时送达。",
        "圣诞快乐！明年也要一起把想法做成作品。",
        "把加班的疲惫留在今年，把好运带进新的一年。",
        "有人惦记你，就是最好的圣诞礼物。",
        "雪落无声，愿你所愿皆成。",
        "拆开这一盒，是一整年的好心情。",
    };

    private static readonly float[] GiftAngles = { 20f, 117f, 203f, 272f, 321f, 66f };

    private Font _font;
    private GameObject _worldRoot;
    private bool _aligned;

    private void Awake()
    {
        _font = CreateFont();
        BuildLighting();
        BuildRig();
        BuildGround();
        BuildTree();
        BuildGifts();
        BuildSnow();
        BuildHud();
        BuildSidePanels();

        var gaze = gameObject.AddComponent<GazeInteractor>();
        gaze.Initialize(EyeCamera, Hud);
        var menu = gameObject.AddComponent<VrMenuController>();
        menu.Initialize(EyeCamera, _font);
        gaze.SetMenu(menu);
        var dragger = gameObject.AddComponent<ToyHandDragger>();
        gaze.SetDragger(dragger);

        GroupWorldObjects();
    }

    private void Update()
    {
        // Place the whole scene in front of wherever the user is actually facing.
        // The XR pose is only valid after the first frames, so wait for it once.
        if (_aligned || _worldRoot == null || !XRCameraRig.HasPose) return;

        Vector3 forward = EyeCamera.transform.forward;
        forward.y = 0f;
        if (forward.sqrMagnitude < 0.01f) return;

        float yaw = Mathf.Atan2(forward.x, forward.z) * Mathf.Rad2Deg;
        _worldRoot.transform.rotation = Quaternion.Euler(0f, yaw, 0f);
        _worldRoot.transform.position = new Vector3(
            EyeCamera.transform.position.x,
            0f,
            EyeCamera.transform.position.z);

        _aligned = true;
        Debug.Log($"WORLD_ALIGNED yaw={yaw:F1} eye={EyeCamera.transform.position:F2}");
    }

    /// <summary>Reparents everything built at runtime under a single movable root.</summary>
    private void GroupWorldObjects()
    {
        var root = new GameObject("World Root");
        var transforms = FindObjectsOfType<Transform>();
        foreach (var candidate in transforms)
        {
            if (candidate.parent != null) continue;
            var go = candidate.gameObject;
            if (go == gameObject || go == root) continue;
            if (go.name == "XR Rig" || go.name == "Gaze Reticle") continue;
            candidate.SetParent(root.transform, true);
        }
        _worldRoot = root;
    }

    private static Font CreateFont()
    {
        Font font = Font.CreateDynamicFontFromOSFont(
            new[] { "Noto Sans CJK SC", "Noto Sans SC", "Source Han Sans SC", "PingFang SC", "Microsoft YaHei", "sans-serif" },
            32);
        if (font == null)
        {
            font = Resources.GetBuiltinResource<Font>("LegacyRuntime.ttf");
        }
        return font;
    }

    private void BuildLighting()
    {
        var lightObject = new GameObject("KeyLight");
        var light = lightObject.AddComponent<Light>();
        light.type = LightType.Directional;
        light.intensity = 1.15f;
        light.color = new Color(1f, 0.96f, 0.90f);
        lightObject.transform.rotation = Quaternion.Euler(48f, -28f, 0f);

        var warmObject = new GameObject("TreeGlow");
        var warm = warmObject.AddComponent<Light>();
        warm.type = LightType.Point;
        warm.intensity = 2.4f;
        warm.range = 3.2f;
        warm.color = new Color(1f, 0.72f, 0.38f);
        warmObject.transform.position = new Vector3(0f, 1.15f, 1.65f);

        RenderSettings.ambientMode = UnityEngine.Rendering.AmbientMode.Flat;
        RenderSettings.ambientLight = new Color(0.34f, 0.40f, 0.52f);
        RenderSettings.fog = false;
    }

    private void BuildRig()
    {
        var rig = new GameObject("XR Rig");
        var cameraObject = new GameObject("Eye Camera");
        cameraObject.transform.SetParent(rig.transform, false);
        cameraObject.tag = "MainCamera";

        var camera = cameraObject.AddComponent<Camera>();
        camera.clearFlags = CameraClearFlags.SolidColor;
        camera.backgroundColor = new Color(0.035f, 0.055f, 0.095f);
        camera.nearClipPlane = 0.05f;
        camera.farClipPlane = 60f;

        cameraObject.AddComponent<AudioListener>();
        cameraObject.AddComponent<XRCameraRig>();
        EyeCamera = camera;
    }

    private void BuildGround()
    {
        var ground = GameObject.CreatePrimitive(PrimitiveType.Plane);
        ground.name = "Snow Ground";
        ground.transform.localScale = new Vector3(6f, 1f, 6f);
        ground.transform.position = Vector3.zero;
        SetColor(ground, new Color(0.93f, 0.96f, 1f));

        var skirt = GameObject.CreatePrimitive(PrimitiveType.Cylinder);
        skirt.name = "Snow Skirt";
        skirt.transform.localScale = new Vector3(1.15f, 0.05f, 1.15f);
        skirt.transform.position = new Vector3(0f, -0.02f, 1.7f);
        SetColor(skirt, new Color(0.72f, 0.82f, 0.94f));
    }

    private void BuildTree()
    {
        var treeRoot = new GameObject("Christmas Tree");
        treeRoot.transform.position = new Vector3(0f, 0f, 1.7f);

        // Prefer the AI generated tree (V2Fun) when it was imported into Resources.
        var model = Resources.Load<GameObject>("ChristmasTree");
        if (model != null)
        {
            var instance = Instantiate(model, treeRoot.transform);
            instance.name = "AI Christmas Tree";
            FitModel(instance, 1.68f);
            ApplyStylizedMaterials(instance);
            Debug.Log("TREE_MODEL loaded from Resources/ChristmasTree");
            return;
        }

        Debug.Log("TREE_MODEL fallback to procedural tree");
        BuildProceduralTree(treeRoot.transform);
    }

    /// <summary>Scales the imported model to a target height and puts its base on the ground.</summary>
    private static void FitModel(GameObject instance, float targetHeight)
    {
        var renderers = instance.GetComponentsInChildren<Renderer>();
        if (renderers.Length == 0) return;

        var bounds = renderers[0].bounds;
        for (int i = 1; i < renderers.Length; i++) bounds.Encapsulate(renderers[i].bounds);

        float scale = targetHeight / Mathf.Max(0.001f, bounds.size.y);
        instance.transform.localScale = Vector3.one * scale;

        bounds = renderers[0].bounds;
        for (int i = 1; i < renderers.Length; i++) bounds.Encapsulate(renderers[i].bounds);

        Vector3 delta = new Vector3(-bounds.center.x, -bounds.min.y, -bounds.center.z);
        instance.transform.position += delta;
    }

    /// <summary>
    /// Replaces imported PBR materials with an unlit textured look so the AI tree
    /// matches the flat, toy-like lighting of the rest of the scene.
    /// </summary>
    private static void ApplyStylizedMaterials(GameObject instance)
    {
        var shader = Shader.Find("Unlit/Texture");
        if (shader == null) shader = Shader.Find("Sprites/Default");
        if (shader == null) return;

        var renderers = instance.GetComponentsInChildren<Renderer>();
        foreach (var renderer in renderers)
        {
            var materials = renderer.materials;
            for (int i = 0; i < materials.Length; i++)
            {
                var source = materials[i];
                var stylized = new Material(shader);
                if (source != null && source.mainTexture != null)
                {
                    stylized.mainTexture = source.mainTexture;
                }
                stylized.color = new Color(1.02f, 1.02f, 1.02f, 1f);
                materials[i] = stylized;
            }
            renderer.materials = materials;
        }
    }

    private void BuildProceduralTree(Transform tree)
    {
        var trunk = GameObject.CreatePrimitive(PrimitiveType.Cylinder);
        trunk.name = "Trunk";
        trunk.transform.SetParent(tree.transform, false);
        trunk.transform.localScale = new Vector3(0.10f, 0.14f, 0.10f);
        trunk.transform.localPosition = new Vector3(0f, 0.14f, 0f);
        SetColor(trunk, new Color(0.42f, 0.27f, 0.16f));

        var tierColors = new[]
        {
            new Color(0.10f, 0.38f, 0.24f),
            new Color(0.12f, 0.46f, 0.28f),
            new Color(0.14f, 0.54f, 0.32f),
            new Color(0.17f, 0.62f, 0.36f),
        };
        var tierRadii = new[] { 0.58f, 0.47f, 0.36f, 0.26f };
        var tierHeights = new[] { 0.52f, 0.48f, 0.44f, 0.40f };
        var tierCenters = new[] { 0.50f, 0.84f, 1.14f, 1.40f };

        for (int i = 0; i < tierRadii.Length; i++)
        {
            var tier = new GameObject("Tier " + (i + 1));
            tier.transform.SetParent(tree, false);
            tier.transform.localPosition = new Vector3(0f, tierCenters[i], 0f);
            var filter = tier.AddComponent<MeshFilter>();
            filter.sharedMesh = CreateConeMesh(tierRadii[i], tierHeights[i], 28);
            var renderer = tier.AddComponent<MeshRenderer>();
            renderer.sharedMaterial = CreateMaterial(tierColors[i]);
        }

        var ornamentColors = new[] { Red, Gold, Blue, Pink };
        var sphereMesh = GetSphereMesh();

        for (int tier = 0; tier < tierRadii.Length; tier++)
        {
            for (int i = 0; i < ornamentColors.Length; i++)
            {
                var ornament = new GameObject("Ornament");
                ornament.transform.SetParent(tree, false);
                float angle = i * 90f + tier * 33f;
                float radius = tierRadii[tier] * 0.68f;
                float rad = angle * Mathf.Deg2Rad;
                ornament.transform.localPosition = new Vector3(
                    Mathf.Cos(rad) * radius,
                    tierCenters[tier] - tierHeights[tier] * 0.2f,
                    Mathf.Sin(rad) * radius);
                ornament.transform.localScale = Vector3.one * 0.075f;
                var filter = ornament.AddComponent<MeshFilter>();
                filter.sharedMesh = sphereMesh;
                var renderer = ornament.AddComponent<MeshRenderer>();
                renderer.sharedMaterial = CreateMaterial(ornamentColors[i], true);
            }
        }

        var starObject = new GameObject("Star");
        starObject.transform.SetParent(tree, false);
        starObject.transform.localPosition = new Vector3(0f, 1.72f, 0f);
        var starFilter = starObject.AddComponent<MeshFilter>();
        starFilter.sharedMesh = sphereMesh;
        starObject.transform.localScale = Vector3.one * 0.17f;
        var starRenderer = starObject.AddComponent<MeshRenderer>();
        starRenderer.sharedMaterial = CreateMaterial(Gold, true);
        starObject.AddComponent<StarBob>();

        for (int i = 0; i < 2; i++)
        {
            var ray = GameObject.CreatePrimitive(PrimitiveType.Cube);
            ray.name = "Star Ray";
            ray.transform.SetParent(starObject.transform, false);
            ray.transform.localScale = new Vector3(3.2f, 0.22f, 0.22f);
            ray.transform.localRotation = Quaternion.Euler(0f, 0f, i == 0 ? 0f : 90f);
            SetColor(ray, Gold, true);
            Destroy(ray.GetComponent<Collider>());
        }
    }

    private void BuildGifts()
    {
        var giftColors = new[] { Red, Blue, Pink, Gold, Purple, Green };
        var ribbonMesh = CreateMaterial(Ribbon, true);

        for (int i = 0; i < 6; i++)
        {
            float rad = GiftAngles[i] * Mathf.Deg2Rad;
            float radius = 0.62f;
            var gift = GameObject.CreatePrimitive(PrimitiveType.Cube);
            gift.name = "Gift " + (i + 1);
            gift.transform.position = new Vector3(
                Mathf.Cos(rad) * radius,
                0.11f,
                1.7f + Mathf.Sin(rad) * radius);
            gift.transform.localScale = Vector3.one * 0.20f;
            gift.transform.rotation = Quaternion.Euler(0f, -GiftAngles[i], 0f);
            SetColor(gift, giftColors[i]);

            var toyPrefab = Resources.Load<GameObject>("Toys/toy_" + (i + 1));
            var component = gift.AddComponent<Gift>();
            component.Initialize(Wishes[i % Wishes.Length], giftColors[i]);
            if (toyPrefab != null) component.AttachToy(toyPrefab, giftColors[i]);

            var ribbonA = GameObject.CreatePrimitive(PrimitiveType.Cube);
            ribbonA.name = "Ribbon A";
            ribbonA.transform.SetParent(gift.transform, false);
            ribbonA.transform.localScale = new Vector3(1.02f, 0.18f, 0.20f);
            ribbonA.GetComponent<MeshRenderer>().sharedMaterial = ribbonMesh;
            Destroy(ribbonA.GetComponent<Collider>());

            var ribbonB = GameObject.CreatePrimitive(PrimitiveType.Cube);
            ribbonB.name = "Ribbon B";
            ribbonB.transform.SetParent(gift.transform, false);
            ribbonB.transform.localScale = new Vector3(0.20f, 0.18f, 1.02f);
            ribbonB.GetComponent<MeshRenderer>().sharedMaterial = ribbonMesh;
            Destroy(ribbonB.GetComponent<Collider>());
        }
    }

    private void BuildSnow()
    {
        var softFlake = CreateSoftCircleTexture(64, 0.30f);

        // Three depth layers: close flakes, far haze, and sparse glints.
        BuildSnowLayer(
            name: "Snow Near",
            position: new Vector3(0f, 1.75f, 1.7f),
            shapeScale: new Vector3(2.6f, 0.35f, 2.6f),
            texture: softFlake,
            color: new Color(1f, 1f, 1f, 0.95f),
            rate: 55f,
            maxParticles: 420,
            lifetime: new Vector2(7f, 12f),
            size: new Vector2(0.012f, 0.030f),
            fallSpeed: new Vector2(0.07f, 0.16f),
            useNoise: true);

        BuildSnowLayer(
            name: "Snow Far",
            position: new Vector3(0f, 2.1f, 1.7f),
            shapeScale: new Vector3(5.0f, 0.6f, 5.0f),
            texture: softFlake,
            color: new Color(0.86f, 0.92f, 1f, 0.55f),
            rate: 70f,
            maxParticles: 520,
            lifetime: new Vector2(10f, 16f),
            size: new Vector2(0.006f, 0.014f),
            fallSpeed: new Vector2(0.04f, 0.09f),
            useNoise: false);

        BuildSnowLayer(
            name: "Snow Glints",
            position: new Vector3(0f, 1.4f, 1.7f),
            shapeScale: new Vector3(2.2f, 1.2f, 2.2f),
            texture: softFlake,
            color: new Color(1f, 0.94f, 0.78f, 0.9f),
            rate: 3.5f,
            maxParticles: 24,
            lifetime: new Vector2(0.7f, 1.6f),
            size: new Vector2(0.010f, 0.022f),
            fallSpeed: new Vector2(0.01f, 0.04f),
            useNoise: false);
    }

    private void BuildSnowLayer(
        string name,
        Vector3 position,
        Vector3 shapeScale,
        Texture texture,
        Color color,
        float rate,
        int maxParticles,
        Vector2 lifetime,
        Vector2 size,
        Vector2 fallSpeed,
        bool useNoise)
    {
        var snowObject = new GameObject(name);
        snowObject.transform.position = position;
        var particles = snowObject.AddComponent<ParticleSystem>();

        var main = particles.main;
        main.loop = true;
        main.prewarm = false; // the world root is re-anchored in front of the user after start
        main.startLifetime = new ParticleSystem.MinMaxCurve(lifetime.x, lifetime.y);
        main.startSpeed = new ParticleSystem.MinMaxCurve(0.02f, 0.08f);
        main.startSize = new ParticleSystem.MinMaxCurve(size.x, size.y);
        main.startRotation = new ParticleSystem.MinMaxCurve(0f, Mathf.PI * 2f);
        main.startColor = color;
        main.gravityModifier = 0f;
        main.maxParticles = maxParticles;
        main.simulationSpace = ParticleSystemSimulationSpace.World;

        var emission = particles.emission;
        emission.rateOverTime = rate;

        var shape = particles.shape;
        shape.shapeType = ParticleSystemShapeType.Box;
        shape.scale = shapeScale;

        var velocity = particles.velocityOverLifetime;
        velocity.enabled = true;
        velocity.space = ParticleSystemSimulationSpace.World;
        velocity.x = new ParticleSystem.MinMaxCurve(-0.03f, 0.03f);
        velocity.y = new ParticleSystem.MinMaxCurve(-fallSpeed.y, -fallSpeed.x);
        velocity.z = new ParticleSystem.MinMaxCurve(-0.03f, 0.03f);

        if (useNoise)
        {
            var noise = particles.noise;
            noise.enabled = true;
            noise.strength = 0.10f;
            noise.frequency = 0.35f;
            noise.scrollSpeed = 0.12f;
            noise.damping = true;
            noise.octaveCount = 2;
            noise.quality = ParticleSystemNoiseQuality.Medium;
        }

        var rotation = particles.rotationOverLifetime;
        rotation.enabled = true;
        rotation.z = new ParticleSystem.MinMaxCurve(-0.6f, 0.6f);

        var sizeOverLifetime = particles.sizeOverLifetime;
        sizeOverLifetime.enabled = true;
        sizeOverLifetime.size = new ParticleSystem.MinMaxCurve(1f, BuildSizeCurve());

        var colorOverLifetime = particles.colorOverLifetime;
        colorOverLifetime.enabled = true;
        colorOverLifetime.color = new ParticleSystem.MinMaxGradient(BuildFadeGradient());

        var renderer = snowObject.GetComponent<ParticleSystemRenderer>();
        renderer.renderMode = ParticleSystemRenderMode.Billboard;
        renderer.sortMode = ParticleSystemSortMode.Distance;
        renderer.maxParticleSize = 0.08f;

        var shader = Shader.Find("Sprites/Default");
        if (shader == null) shader = Shader.Find("Particles/Standard Unlit");
        if (shader == null) shader = DefaultShader;
        var material = new Material(shader)
        {
            mainTexture = texture,
            color = Color.white,
        };
        renderer.sharedMaterial = material;
    }

    private static AnimationCurve BuildSizeCurve()
    {
        var curve = new AnimationCurve();
        curve.AddKey(0f, 0.55f);
        curve.AddKey(0.15f, 1f);
        curve.AddKey(0.7f, 0.92f);
        curve.AddKey(1f, 0.45f);
        return curve;
    }

    private static Gradient BuildFadeGradient()
    {
        var gradient = new Gradient();
        gradient.SetKeys(
            new[]
            {
                new GradientColorKey(Color.white, 0f),
                new GradientColorKey(Color.white, 1f),
            },
            new[]
            {
                new GradientAlphaKey(0f, 0f),
                new GradientAlphaKey(1f, 0.12f),
                new GradientAlphaKey(0.9f, 0.75f),
                new GradientAlphaKey(0f, 1f),
            });
        return gradient;
    }

    /// <summary>
    /// Radial falloff texture: a bright core with a quick, soft edge, so flakes stay
    /// readable instead of blooming into large soft discs.
    /// </summary>
    private static Texture2D CreateSoftCircleTexture(int resolution, float coreRadius)
    {
        var texture = new Texture2D(resolution, resolution, TextureFormat.RGBA32, false)
        {
            wrapMode = TextureWrapMode.Clamp,
            filterMode = FilterMode.Bilinear,
        };

        var pixels = new Color32[resolution * resolution];
        float half = resolution * 0.5f;
        for (int y = 0; y < resolution; y++)
        {
            for (int x = 0; x < resolution; x++)
            {
                float dx = (x + 0.5f - half) / half;
                float dy = (y + 0.5f - half) / half;
                float distance = Mathf.Sqrt(dx * dx + dy * dy);

                float alpha;
                if (distance <= coreRadius) alpha = 1f;
                else alpha = Mathf.Pow(1f - Mathf.Clamp01((distance - coreRadius) / (1f - coreRadius)), 1.8f);

                byte value = (byte)Mathf.RoundToInt(Mathf.Clamp01(alpha) * 255f);
                pixels[y * resolution + x] = new Color32(255, 255, 255, value);
            }
        }

        texture.SetPixels32(pixels);
        texture.Apply(false, true);
        return texture;
    }

    private void BuildHud()
    {
        // Deliberately small and translucent so it reads as part of the scene.
        var canvas = CreateCanvas("HUD", new Vector2(720f, 150f), new Vector3(0f, 1.26f, 1.12f), Quaternion.identity);
        AddPanel(canvas.transform, new Vector2(720f, 150f), Vector2.zero, new Color(0.03f, 0.06f, 0.09f, 0.20f));

        CreateText(canvas.transform, "圣诞雪屋", 26, FontStyle.Normal,
            new Vector2(680f, 34f), new Vector2(0f, 46f), new Color(0.95f, 0.93f, 0.88f, 0.9f));
        var counter = CreateText(canvas.transform, "已拆礼物  0 / 6", 22, FontStyle.Normal,
            new Vector2(680f, 30f), new Vector2(0f, 12f), new Color(1f, 0.82f, 0.42f, 0.95f));
        var message = CreateText(canvas.transform, "注视礼物约 1 秒拆开",
            20, FontStyle.Normal, new Vector2(680f, 62f), new Vector2(0f, -44f), new Color(0.86f, 0.89f, 0.94f, 0.82f));

        var presence = canvas.gameObject.AddComponent<UiPresence>();
        presence.Initialize(EyeCamera.transform, 0.40f, 1f, 9f);

        Hud = gameObject.AddComponent<HudController>();
        Hud.Initialize(counter, message, 6);
        Hud.SetBubbleContext(EyeCamera, _font);
    }

    private void BuildSidePanels()
    {
        var softText = new Color(0.90f, 0.90f, 0.87f, 0.92f);
        var panelSize = new Vector2(460f, 560f);

        var guideCanvas = CreateCanvas("Guide Panel", panelSize,
            new Vector3(-1.02f, 1.20f, 1.30f), Quaternion.Euler(0f, -36f, 0f));
        AddPanel(guideCanvas.transform, panelSize, Vector2.zero, new Color(0.02f, 0.05f, 0.08f, 0.10f));
        CreateText(guideCanvas.transform, "玩法", 26, FontStyle.Normal,
            new Vector2(400f, 40f), new Vector2(0f, 236f), softText);
        CreateText(guideCanvas.transform,
            "抬头看雪，星星会呼吸\n" +
            "注视礼物约 1 秒拆开\n" +
            "每份礼物是一句祝福\n" +
            "两块面板只在你看它时出现",
            22, FontStyle.Normal, new Vector2(380f, 420f), new Vector2(0f, -10f), new Color(0.84f, 0.87f, 0.92f, 0.86f));
        var guidePresence = guideCanvas.gameObject.AddComponent<UiPresence>();
        guidePresence.Initialize(EyeCamera.transform, 0f, 0.95f, 14f);

        var wishCanvas = CreateCanvas("Wish Panel", panelSize,
            new Vector3(1.02f, 1.20f, 1.30f), Quaternion.Euler(0f, 36f, 0f));
        AddPanel(wishCanvas.transform, panelSize, Vector2.zero, new Color(0.02f, 0.05f, 0.08f, 0.10f));
        CreateText(wishCanvas.transform, "心愿单", 26, FontStyle.Normal,
            new Vector2(400f, 40f), new Vector2(0f, 236f), softText);
        var wishText = CreateText(wishCanvas.transform, "还没有拆开礼物",
            22, FontStyle.Normal, new Vector2(380f, 420f), new Vector2(0f, -10f), new Color(0.84f, 0.87f, 0.92f, 0.86f));
        wishText.alignment = TextAnchor.UpperLeft;
        var wishPresence = wishCanvas.gameObject.AddComponent<UiPresence>();
        wishPresence.Initialize(EyeCamera.transform, 0f, 0.95f, 14f);

        Hud.AttachWishList(wishText);
    }

    private Canvas CreateCanvas(string name, Vector2 size, Vector3 position, Quaternion rotation)
    {
        var canvasObject = new GameObject(name);
        canvasObject.transform.position = position;
        canvasObject.transform.rotation = rotation;
        canvasObject.transform.localScale = Vector3.one * 0.001f;

        var canvas = canvasObject.AddComponent<Canvas>();
        canvas.renderMode = RenderMode.WorldSpace;
        var rect = canvas.GetComponent<RectTransform>();
        rect.sizeDelta = size;

        canvasObject.AddComponent<CanvasScaler>();
        canvasObject.AddComponent<GraphicRaycaster>();
        return canvas;
    }

    private void AddPanel(Transform parent, Vector2 size, Vector2 position, Color color)
    {
        var panelObject = new GameObject("Panel Background");
        panelObject.transform.SetParent(parent, false);
        var rect = panelObject.AddComponent<RectTransform>();
        rect.sizeDelta = size;
        rect.anchoredPosition = position;
        var image = panelObject.AddComponent<Image>();
        image.color = color;
        image.raycastTarget = false;
    }

    private Text CreateText(Transform parent, string content, int fontSize, FontStyle style,
        Vector2 size, Vector2 position, Color color)
    {
        var textObject = new GameObject("Text");
        textObject.transform.SetParent(parent, false);
        var rect = textObject.AddComponent<RectTransform>();
        rect.sizeDelta = size;
        rect.anchoredPosition = position;

        var text = textObject.AddComponent<Text>();
        text.font = _font;
        text.fontSize = fontSize;
        text.fontStyle = style;
        text.text = content;
        text.color = color;
        text.alignment = TextAnchor.MiddleCenter;
        text.horizontalOverflow = HorizontalWrapMode.Wrap;
        text.verticalOverflow = VerticalWrapMode.Overflow;
        text.raycastTarget = false;
        return text;
    }

    private static Material CreateMaterial(Color color, bool unlit = false)
    {
        var shader = unlit ? Shader.Find("Unlit/Color") : null;
        if (shader == null) shader = Shader.Find("Standard");
        if (shader == null) shader = DefaultShader;
        var material = new Material(shader);
        material.color = color;
        return material;
    }

    private static Shader _defaultShader;

    /// <summary>
    /// Built-in shaders can be stripped from player builds, so fall back to the
    /// shader that ships with primitive meshes.
    /// </summary>
    private static Shader DefaultShader
    {
        get
        {
            if (_defaultShader == null)
            {
                var probe = GameObject.CreatePrimitive(PrimitiveType.Cube);
                var renderer = probe.GetComponent<MeshRenderer>();
                if (renderer != null && renderer.sharedMaterial != null)
                {
                    _defaultShader = renderer.sharedMaterial.shader;
                }
                Destroy(probe);
            }
            return _defaultShader;
        }
    }

    private static void SetColor(GameObject target, Color color, bool unlit = false)
    {
        var renderer = target.GetComponent<MeshRenderer>();
        if (renderer != null)
        {
            renderer.sharedMaterial = CreateMaterial(color, unlit);
        }
    }

    private static Mesh GetSphereMesh()
    {
        var temp = GameObject.CreatePrimitive(PrimitiveType.Sphere);
        var mesh = temp.GetComponent<MeshFilter>().sharedMesh;
        Destroy(temp);
        return mesh;
    }

    /// <summary>Builds a simple cone mesh (radius at the base, apex on top).</summary>
    private static Mesh CreateConeMesh(float radius, float height, int segments)
    {
        var vertices = new Vector3[segments + 2];
        var normals = new Vector3[segments + 2];
        var uv = new Vector2[segments + 2];
        var triangles = new int[segments * 6];

        vertices[0] = new Vector3(0f, height * 0.5f, 0f);
        normals[0] = Vector3.up;
        uv[0] = new Vector2(0.5f, 1f);

        float halfHeight = height * 0.5f;
        for (int i = 0; i <= segments; i++)
        {
            float angle = (float)i / segments * Mathf.PI * 2f;
            float x = Mathf.Cos(angle) * radius;
            float z = Mathf.Sin(angle) * radius;
            vertices[i + 1] = new Vector3(x, -halfHeight, z);
            normals[i + 1] = new Vector3(x, radius / height, z).normalized;
            uv[i + 1] = new Vector2((float)i / segments, 0f);
        }

        int index = 0;
        for (int i = 0; i < segments; i++)
        {
            triangles[index++] = 0;
            triangles[index++] = i + 2;
            triangles[index++] = i + 1;
        }

        var mesh = new Mesh { name = "Cone" };
        mesh.vertices = vertices;
        mesh.normals = normals;
        mesh.uv = uv;
        mesh.triangles = triangles;
        mesh.RecalculateBounds();
        return mesh;
    }
}
