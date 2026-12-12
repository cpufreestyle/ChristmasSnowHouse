using UnityEngine;

/// <summary>Creates the world once the (empty) scene has loaded.</summary>
public static class AppBootstrap
{
    [RuntimeInitializeOnLoadMethod(RuntimeInitializeLoadType.AfterSceneLoad)]
    private static void Boot()
    {
        if (Object.FindFirstObjectByType<ChristmasWorld>() != null) return;
        var root = new GameObject("ChristmasWorld");
        Object.DontDestroyOnLoad(root);
        root.AddComponent<ChristmasWorld>();
    }
}
