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
        return true;
    }

    private void Update()
    {
        if (Opened)
        {
            transform.localScale = Vector3.Lerp(transform.localScale, _targetScale, Time.deltaTime * 8f);
        }
    }
}
