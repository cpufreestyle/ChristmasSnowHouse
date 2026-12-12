using UnityEngine;

/// <summary>
/// Head-gaze dwell interaction: look at a gift for a moment to open it.
/// Works without controller bindings, so the same build runs on PICO and Quest.
/// </summary>
public class GazeInteractor : MonoBehaviour
{
    private const float DwellSeconds = 1.0f;
    private const float MaxDistance = 8f;

    private Camera _camera;
    private HudController _hud;
    private Transform _reticle;
    private Renderer _reticleRenderer;
    private Gift _current;
    private float _dwell;

    public void Initialize(Camera eyeCamera, HudController hud)
    {
        _camera = eyeCamera;
        _hud = hud;
        BuildReticle();
    }

    private void BuildReticle()
    {
        var reticle = GameObject.CreatePrimitive(PrimitiveType.Sphere);
        reticle.name = "Gaze Reticle";
        Destroy(reticle.GetComponent<Collider>());

        var shader = Shader.Find("Unlit/Color");
        if (shader == null) shader = Shader.Find("Standard");
        if (shader == null)
        {
            var probe = GameObject.CreatePrimitive(PrimitiveType.Cube);
            shader = probe.GetComponent<MeshRenderer>().sharedMaterial.shader;
            Destroy(probe);
        }
        var material = new Material(shader);
        material.color = new Color(1f, 0.84f, 0.35f);

        _reticleRenderer = reticle.GetComponent<Renderer>();
        _reticleRenderer.sharedMaterial = material;
        reticle.transform.localScale = Vector3.one * 0.012f;
        reticle.SetActive(false);
        _reticle = reticle.transform;
    }

    private void Update()
    {
        if (_camera == null) return;

        Ray ray = new Ray(_camera.transform.position, _camera.transform.forward);
        if (!Physics.Raycast(ray, out RaycastHit hit, MaxDistance))
        {
            ResetDwell();
            return;
        }

        var gift = hit.collider.GetComponentInParent<Gift>();
        if (gift == null || gift.Opened)
        {
            ResetDwell();
            return;
        }

        _reticle.gameObject.SetActive(true);
        _reticle.position = hit.point + hit.normal * 0.01f;
        _reticle.localScale = Vector3.one * Mathf.Lerp(0.012f, 0.03f, _dwell / DwellSeconds);

        if (gift != _current)
        {
            _current = gift;
            _dwell = 0f;
        }

        _dwell += Time.deltaTime;
        if (_dwell >= DwellSeconds)
        {
            if (gift.Open())
            {
                _hud.GiftOpened(gift.Wish);
            }
            ResetDwell();
        }
    }

    private void ResetDwell()
    {
        _current = null;
        _dwell = 0f;
        if (_reticle != null)
        {
            _reticle.gameObject.SetActive(false);
        }
    }
}
