using System.IO;
using System.Linq;
using UnityEditor;
using UnityEditor.Build;
using UnityEditor.Build.Reporting;
using UnityEditor.SceneManagement;
using UnityEditor.XR.Management;
using UnityEditor.XR.Management.Metadata;
using UnityEngine;
using UnityEngine.Rendering;
using UnityEngine.XR.Management;
using UnityEngine.XR.OpenXR;
using UnityEngine.XR.OpenXR.Features;

/// <summary>
/// Batch-mode configuration + Android build.
/// One OpenXR APK is produced and it targets both PICO Space Pro and Meta Quest 3.
///
/// Usage:
///   Unity -batchmode -quit -projectPath . -buildTarget Android \
///         -executeMethod ProjectBuilder.ConfigureAndBuild -logFile build.log
/// </summary>
public static class ProjectBuilder
{
    private const string ScenePath = "Assets/Scenes/Main.unity";
    private const string OutputDirectory = "Builds";
    private const string OutputApk = "Builds/ChristmasSnowHouse.apk";
    private const string PackageId = "com.trae.christmasxr";

    [MenuItem("Christmas/Build Android APK")]
    public static void BuildFromMenu()
    {
        ConfigureAndBuild();
    }

    public static void ConfigureAndBuild()
    {
        ConfigureAndroidTools();
        ConfigurePlayer();
        ConfigureGraphics();
        ConfigureOpenXR();
        EnsureScene();

        Directory.CreateDirectory(OutputDirectory);

        var options = new BuildPlayerOptions
        {
            scenes = new[] { ScenePath },
            locationPathName = OutputApk,
            target = BuildTarget.Android,
            targetGroup = BuildTargetGroup.Android,
            options = BuildOptions.None,
        };

        BuildReport report = BuildPipeline.BuildPlayer(options);
        Debug.Log($"BUILD_RESULT: {report.summary.result} size={report.summary.totalSize} " +
                  $"errors={report.summary.totalErrors} output={OutputApk}");
    }

    private static void ConfigureAndroidTools()
    {
        string home = System.Environment.GetFolderPath(System.Environment.SpecialFolder.UserProfile);
        string sdk = Path.Combine(home, "Library/Android/sdk");
        string ndk = Path.Combine(sdk, "ndk/23.1.7779620");
        string jdk = "/Applications/Tuanjie/Hub/Editor/2022.3.62t15/PlaybackEngines/AndroidPlayer/OpenJDK";

        if (Directory.Exists(sdk)) UnityEditor.Android.AndroidExternalToolsSettings.sdkRootPath = sdk;
        if (Directory.Exists(ndk)) UnityEditor.Android.AndroidExternalToolsSettings.ndkRootPath = ndk;
        if (Directory.Exists(jdk)) UnityEditor.Android.AndroidExternalToolsSettings.jdkRootPath = jdk;

        Debug.Log($"ANDROID_TOOLS: sdk={UnityEditor.Android.AndroidExternalToolsSettings.sdkRootPath} " +
                  $"ndk={UnityEditor.Android.AndroidExternalToolsSettings.ndkRootPath} " +
                  $"jdk={UnityEditor.Android.AndroidExternalToolsSettings.jdkRootPath}");
    }

    private static void ConfigureGraphics()
    {
        // Keep runtime Shader.Find lookups working in player builds.
        var graphicsSettings = AssetDatabase.LoadAllAssetsAtPath("ProjectSettings/GraphicsSettings.asset").FirstOrDefault();
        if (graphicsSettings == null) return;

        var serialized = new SerializedObject(graphicsSettings);
        var shaders = serialized.FindProperty("m_AlwaysIncludedShaders");
        if (shaders == null) return;

        string[] required = { "Standard", "Unlit/Color", "Unlit/Texture", "Particles/Standard Unlit", "Sprites/Default" };
        foreach (string shaderName in required)
        {
            Shader shader = Shader.Find(shaderName);
            if (shader == null) continue;

            bool present = false;
            for (int i = 0; i < shaders.arraySize; i++)
            {
                if (shaders.GetArrayElementAtIndex(i).objectReferenceValue == shader)
                {
                    present = true;
                    break;
                }
            }
            if (present) continue;

            shaders.arraySize++;
            shaders.GetArrayElementAtIndex(shaders.arraySize - 1).objectReferenceValue = shader;
        }

        serialized.ApplyModifiedProperties();
        AssetDatabase.SaveAssets();
        Debug.Log("GRAPHICS_SHADERS: always-included list updated");
    }

    private static void ConfigurePlayer()
    {
        PlayerSettings.companyName = "TRAE Community";
        PlayerSettings.productName = "Christmas Snow House";
        PlayerSettings.SetApplicationIdentifier(NamedBuildTarget.Android, PackageId);
        PlayerSettings.SetScriptingBackend(NamedBuildTarget.Android, ScriptingImplementation.IL2CPP);
        PlayerSettings.Android.targetArchitectures = AndroidArchitecture.ARM64;
        PlayerSettings.Android.minSdkVersion = AndroidSdkVersions.AndroidApiLevel29;
        PlayerSettings.Android.targetSdkVersion = (AndroidSdkVersions)34;
        PlayerSettings.Android.forceInternetPermission = false;
        PlayerSettings.defaultInterfaceOrientation = UIOrientation.LandscapeLeft;
        PlayerSettings.colorSpace = ColorSpace.Linear;
        PlayerSettings.gpuSkinning = false;
        PlayerSettings.stereoRenderingPath = StereoRenderingPath.Instancing;

        // GLES3 keeps the build compatible with both PICO OS 6 and Quest 3.
        PlayerSettings.SetUseDefaultGraphicsAPIs(BuildTarget.Android, false);
        PlayerSettings.SetGraphicsAPIs(BuildTarget.Android, new[] { GraphicsDeviceType.OpenGLES3 });

        QualitySettings.vSyncCount = 0;
        QualitySettings.antiAliasing = 4;
        QualitySettings.shadows = ShadowQuality.Disable;
    }

    private static void ConfigureOpenXR()
    {
        // 1) Make sure XR Plug-in Management settings exist for Android.
        EditorBuildSettings.TryGetConfigObject(XRGeneralSettings.k_SettingsKey, out XRGeneralSettingsPerBuildTarget buildTargetSettings);
        if (buildTargetSettings == null)
        {
            buildTargetSettings = ScriptableObject.CreateInstance<XRGeneralSettingsPerBuildTarget>();
            Directory.CreateDirectory("Assets/XR");
            AssetDatabase.CreateAsset(buildTargetSettings, "Assets/XR/XRGeneralSettingsPerBuildTarget.asset");
            EditorBuildSettings.AddConfigObject(XRGeneralSettings.k_SettingsKey, buildTargetSettings, true);
        }

        XRGeneralSettings generalSettings = buildTargetSettings.SettingsForBuildTarget(BuildTargetGroup.Android);
        if (generalSettings == null)
        {
            generalSettings = ScriptableObject.CreateInstance<XRGeneralSettings>();
            buildTargetSettings.SetSettingsForBuildTarget(BuildTargetGroup.Android, generalSettings);
            AssetDatabase.AddObjectToAsset(generalSettings, buildTargetSettings);
        }

        if (generalSettings.Manager == null)
        {
            var manager = ScriptableObject.CreateInstance<XRManagerSettings>();
            generalSettings.Manager = manager;
            AssetDatabase.AddObjectToAsset(manager, buildTargetSettings);
        }

        XRPackageMetadataStore.AssignLoader(generalSettings.Manager, "UnityEngine.XR.OpenXR.OpenXRLoader", BuildTargetGroup.Android);

        // 2) Enable required OpenXR features by name so this script does not depend on
        //    package-specific compile-time types.
        OpenXRSettings openXRSettings = OpenXRSettings.GetSettingsForBuildTargetGroup(BuildTargetGroup.Android);
        if (openXRSettings == null)
        {
            Debug.LogWarning("OPENXR_SETTINGS_MISSING");
            return;
        }

        openXRSettings.renderMode = OpenXRSettings.RenderMode.SinglePassInstanced;

        var features = openXRSettings.GetFeatures<OpenXRFeature>();
        foreach (var feature in features)
        {
            if (feature == null) continue;
            string typeName = feature.GetType().Name;
            bool shouldEnable =
                typeName.Contains("MetaQuest") ||
                typeName.Contains("QuestSupport") ||
                typeName.Contains("OculusTouch") ||
                typeName.Contains("HandInteraction") ||
                typeName.Contains("HandTracking") ||
                typeName.Contains("PalmPose");

            if (shouldEnable && !feature.enabled)
            {
                feature.enabled = true;
                EditorUtility.SetDirty(openXRSettings);
                Debug.Log($"OPENXR_FEATURE_ENABLED: {typeName}");
            }
        }

        string enabledNames = string.Join(",", features.Where(f => f != null && f.enabled).Select(f => f.GetType().Name));
        string allNames = string.Join(",", features.Where(f => f != null).Select(f => $"{f.GetType().Name}={f.enabled}"));
        Debug.Log($"OPENXR_FEATURES: {enabledNames}");
        Debug.Log($"OPENXR_ALL_FEATURES: {allNames}");

        AssetDatabase.SaveAssets();
    }

    private static void EnsureScene()
    {
        if (!File.Exists(ScenePath))
        {
            Directory.CreateDirectory("Assets/Scenes");
            var scene = EditorSceneManager.NewScene(NewSceneSetup.EmptyScene, NewSceneMode.Single);
            EditorSceneManager.SaveScene(scene, ScenePath);
            Debug.Log($"SCENE_CREATED: {ScenePath}");
        }

        EditorBuildSettings.scenes = new[] { new EditorBuildSettingsScene(ScenePath, true) };
    }
}
