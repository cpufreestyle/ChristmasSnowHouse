using System.Collections.Generic;
using UnityEngine;

/// <summary>A single gift box that opens when the user keeps looking at it.</summary>
public class Gift : MonoBehaviour
{
    public static readonly List<Gift> All = new List<Gift>();

    public string Wish { get; private set; }
    public bool Opened { get; private set; }

    private Color _baseColor;
    private Material _material;
    private Vector3 _targetScale;

    private void OnEnable()
    {
        if (!All.Contains(this)) All.Add(this);
    }

    private void OnDisable()
    {
        All.Remove(this);
    }

    public void Initialize(string wish, Color color)
    {
        Wish = wish;
        _baseColor = color;
        _targetScale = transform.localScale;

        var renderer = GetComponent<Renderer>();
        if (renderer != null)
        {
            // Instance the material so each gift can change color independently.
            _material = renderer.material;
            _material.color = color;
        }

        // Enlarge the hit area beyond the visible box so gaze selection is forgiving.
        var box = GetComponent<BoxCollider>();
        if (box != null)
        {
            box.size = new Vector3(1.5f, 1.5f, 1.5f);
        }
    }

    private GameObject _toy;
    public GameObject Toy => _toy;
    private float _toyReveal;
    private bool _toyRevealLogged;
    private Vector3 _toyHome;
    private Vector3 _toyBaseScale;

    public void AttachToy(GameObject prefab, Color color)
    {
        if (prefab == null) return;
        _toy = Instantiate(prefab, transform.parent);
        _toy.name = "Toy " + gameObject.name;
        FitToy(_toy);
        _toyBaseScale = _toy.transform.localScale;
        _toy.transform.position = transform.position;
        _toy.transform.rotation = transform.rotation;

        var camera = Camera.main;
        var world = FindFirstObjectByType<ChristmasWorld>();
        if (world != null && world.EyeCamera != null) camera = world.EyeCamera;
        if (camera != null)
        {
            var forward = camera.transform.position - transform.position;
            forward.y = 0f;
            if (forward.sqrMagnitude > 0.0001f)
            {
                _toy.transform.rotation = Quaternion.LookRotation(forward.normalized, Vector3.up);
            }
        }

        var shader = Shader.Find("Unlit/Color");
        if (shader == null) shader = Shader.Find("Standard");
        var toyMaterial = new Material(shader);
        toyMaterial.color = Color.Lerp(color, Color.white, 0.15f);
        var toyRenderers = _toy.GetComponentsInChildren<Renderer>();
        foreach (var renderer in toyRenderers) renderer.sharedMaterial = toyMaterial;

        if (toyRenderers.Length > 0)
        {
            var bounds = toyRenderers[0].bounds;
            for (int i = 1; i < toyRenderers.Length; i++) bounds.Encapsulate(toyRenderers[i].bounds);
            _toy.transform.position += transform.position - bounds.center;
        }
        _toyHome = _toy.transform.position;
        _toy.transform.position = _toyHome + Vector3.down * 0.14f;
        _toy.transform.localScale = Vector3.zero;
        _toy.SetActive(false);
        Debug.Log($"TOY_ATTACHED {gameObject.name} scale={_toyBaseScale:F3} home={_toyHome}");
    }

    private static void FitToy(GameObject instance)
    {
        var renderers = instance.GetComponentsInChildren<Renderer>();
        if (renderers.Length == 0) return;
        var bounds = renderers[0].bounds;
        for (int i = 1; i < renderers.Length; i++) bounds.Encapsulate(renderers[i].bounds);
        float scale = 0.32f / Mathf.Max(0.001f, bounds.size.y);
        instance.transform.localScale *= scale;
    }

    public bool Open()
    {
        if (Opened) return false;
        Opened = true;

        if (_material != null)
        {
            _material.color = new Color(1f, 0.78f, 0.24f);
            _material.EnableKeyword("_EMISSION");
            _material.SetColor("_EmissionColor", new Color(0.45f, 0.32f, 0.05f));
        }

        _targetScale = transform.localScale * 1.35f;
        if (_toy != null)
        {
            _toy.SetActive(true);
            _toyReveal = 0.001f;
        }
        Debug.Log($"GIFT_OPENED {gameObject.name} toy={_toy != null}");
        return true;
    }

    private void Update()
    {
        if (Opened)
        {
            transform.localScale = Vector3.Lerp(transform.localScale, _targetScale, Time.deltaTime * 8f);
        }

        if (_toy != null && _toyReveal > 0f)
        {
            if (_toyReveal < 1f) _toyReveal = Mathf.Min(1f, _toyReveal + Time.deltaTime * 1.4f);
            float t = _toyReveal;
            float eased = 1f - (1f - t) * (1f - t) * (1f - t);
            _toy.transform.position = _toyHome + Vector3.up * (0.16f * eased);
            _toy.transform.localScale = _toyBaseScale * eased;
            _toy.transform.Rotate(0f, Time.deltaTime * 55f, 0f, Space.Self);
            if (_toyReveal >= 1f && !_toyRevealLogged)
            {
                _toyRevealLogged = true;
                var renderers = _toy.GetComponentsInChildren<Renderer>();
                if (renderers.Length > 0)
                {
                    var revealBounds = renderers[0].bounds;
                    for (int i = 1; i < renderers.Length; i++) revealBounds.Encapsulate(renderers[i].bounds);
                    Debug.Log($"TOY_REVEALED {gameObject.name} pos={_toy.transform.position} scale={_toy.transform.localScale} center={revealBounds.center} size={revealBounds.size}");
                }
            }
        }
    }
}
