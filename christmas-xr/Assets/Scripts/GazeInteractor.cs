using UnityEngine;

/// <summary>
/// Head-gaze dwell interaction: look at a gift for a moment to open it.
/// A collider raycast is the primary hit test; a small angular fallback keeps
/// selection working even when the collider is missed by a few degrees.
/// </summary>
public class GazeInteractor : MonoBehaviour
{
    private const float DwellSeconds = 0.9f;
    private const float MaxDistance = 7f;
    private const float SphereRadius = 0.06f;
    private const float FallbackMaxAngle = 4.5f;

    private Camera _camera;
    private HudController _hud;
    private VrMenuController _menu;
    private ToyHandDragger _dragger;
    private Transform _reticle;
    private Gift _current;
    private float _dwell;
    private int _colliderCount;

    public void Initialize(Camera eyeCamera, HudController hud)
    {
        _camera = eyeCamera;
        _hud = hud;
        BuildReticle();
        _colliderCount = Object.FindObjectsOfType<Collider>().Length;
        Debug.Log($"GAZE_READY colliders={_colliderCount} gifts={Gift.All.Count}");
    }

    public void SetMenu(VrMenuController menu)
    {
        _menu = menu;
    }

    public void SetDragger(ToyHandDragger dragger)
    {
        _dragger = dragger;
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
        material.color = new Color(0.98f, 0.90f, 0.72f, 0.85f);

        var renderer = reticle.GetComponent<Renderer>();
        renderer.sharedMaterial = material;
        reticle.transform.localScale = Vector3.one * 0.006f;
        reticle.SetActive(false);
        _reticle = reticle.transform;
    }

    private void Update()
    {
        if (_camera == null) return;

        if (_menu != null && _menu.IsOpen)
        {
            ResetDwell();
            if (_reticle != null) _reticle.gameObject.SetActive(false);
            return;
        }
        if (_dragger != null && _dragger.IsDragging)
        {
            ResetDwell();
            if (_reticle != null) _reticle.gameObject.SetActive(false);
            return;
        }

        // Wait until the head pose is real; an identity pose would fire a hit at the floor.
        if (!XRCameraRig.HasPose)
        {
            ResetDwell();
            return;
        }

        Vector3 origin = _camera.transform.position;
        Vector3 forward = _camera.transform.forward;
        var ray = new Ray(origin, forward);

        Gift target = null;
        Vector3 focusPoint = origin + forward * 2f;

        if (Physics.SphereCast(ray, SphereRadius, out RaycastHit hit, MaxDistance))
        {
            target = hit.collider.GetComponentInParent<Gift>();
            if (target != null) focusPoint = hit.point;
        }

        if (target == null)
        {
            target = FindByAngle(origin, forward, out focusPoint);
        }

        if (target == null || target.Opened)
        {
            ResetDwell();
            return;
        }

        if (_reticle != null)
        {
            _reticle.gameObject.SetActive(true);
            _reticle.position = focusPoint;
            _reticle.localScale = Vector3.one * Mathf.Lerp(0.006f, 0.019f, _dwell / DwellSeconds);
        }

        if (target != _current)
        {
            _current = target;
            _dwell = 0f;
        }

        _dwell += Time.deltaTime;
        if (_dwell >= DwellSeconds)
        {
            if (target.Open())
            {
                _hud.GiftOpened(target.Wish, target.transform.position);
                Debug.Log($"GAZE_OPENED {target.name}");
            }
            ResetDwell();
        }
    }

    private static Gift FindByAngle(Vector3 origin, Vector3 forward, out Vector3 focusPoint)
    {
        Gift best = null;
        float bestAngle = FallbackMaxAngle;
        focusPoint = origin + forward * 2f;

        var all = Gift.All;
        for (int i = 0; i < all.Count; i++)
        {
            var gift = all[i];
            if (gift == null || gift.Opened) continue;

            Vector3 toGift = gift.transform.position - origin;
            float distance = toGift.magnitude;
            if (distance < 0.2f || distance > MaxDistance) continue;

            float angle = Vector3.Angle(forward, toGift);
            if (angle < bestAngle)
            {
                bestAngle = angle;
                best = gift;
                focusPoint = gift.transform.position;
            }
        }

        return best;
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
