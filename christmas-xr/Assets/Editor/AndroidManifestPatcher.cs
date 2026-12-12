using System.IO;
using System.Linq;
using System.Xml.Linq;
using UnityEditor.Android;

/// <summary>
/// Injects the metadata that PICO OS needs to launch the OpenXR app in VR mode.
/// The same manifest keeps the Meta Quest VR category, so one APK serves both devices.
/// </summary>
public class AndroidManifestPatcher : IPostGenerateGradleAndroidProject
{
    private static readonly XNamespace Android = "http://schemas.android.com/apk/res/android";

    public int callbackOrder => 0;

    public void OnPostGenerateGradleAndroidProject(string path)
    {
        string manifestPath = Path.Combine(path, "src/main/AndroidManifest.xml");
        if (!File.Exists(manifestPath)) return;

        var document = XDocument.Load(manifestPath);
        var root = document.Root;
        if (root == null) return;

        AddFeature(root);
        PatchApplication(root);

        document.Save(manifestPath);
    }

    private static void AddFeature(XElement root)
    {
        bool exists = root.Elements("uses-feature")
            .Any(e => (string)e.Attribute(Android + "name") == "android.hardware.vr.headtracking");
        if (exists) return;

        root.Add(new XElement("uses-feature",
            new XAttribute(Android + "name", "android.hardware.vr.headtracking"),
            new XAttribute(Android + "version", "1"),
            new XAttribute(Android + "required", "true")));
    }

    private static void PatchApplication(XElement root)
    {
        var application = root.Element("application");
        if (application == null) return;

        AddMetaData(application, "pvr.app.type", "vr");
        AddMetaData(application, "pvr.display.orientation", "180");
        AddMetaData(application, "pvr.sdk.version", "OpenXR");

        var activity = application.Elements("activity").FirstOrDefault();
        if (activity == null) return;

        var intentFilter = activity.Elements("intent-filter").FirstOrDefault();
        if (intentFilter == null) return;

        bool hasPicoCategory = intentFilter.Elements("category")
            .Any(e => (string)e.Attribute(Android + "name") == "com.pico.intent.category.VR");
        if (!hasPicoCategory)
        {
            intentFilter.Add(new XElement("category",
                new XAttribute(Android + "name", "com.pico.intent.category.VR")));
        }

        bool hasQuestCategory = intentFilter.Elements("category")
            .Any(e => (string)e.Attribute(Android + "name") == "com.oculus.intent.category.VR");
        if (!hasQuestCategory)
        {
            intentFilter.Add(new XElement("category",
                new XAttribute(Android + "name", "com.oculus.intent.category.VR")));
        }
    }

    private static void AddMetaData(XElement application, string name, string value)
    {
        bool exists = application.Elements("meta-data")
            .Any(e => (string)e.Attribute(Android + "name") == name);
        if (exists) return;

        application.Add(new XElement("meta-data",
            new XAttribute(Android + "name", name),
            new XAttribute(Android + "value", value)));
    }
}
