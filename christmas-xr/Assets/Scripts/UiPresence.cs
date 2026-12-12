using UnityEngine;

/// <summary>
/// Keeps world-space UI unobtrusive: panels stay dim (or almost invisible) until the
/// user looks at them, then fade in softly.
/// </summary>
[RequireComponent(typeof(CanvasGroup))]
public class UiPresence : MonoBehaviour
{
    private CanvasGroup _group;
    private Transform _eye;
    private float _idleAlpha = 0.15f;
    private float _activeAlpha = 1f;
    private float _activeAngle = 12f;
    private float _fadeSpeed = 4f;

    public void Initialize(Transform eye, float idleAlpha, float activeAlpha, float activeAngle)
    {
        _eye = eye;
        _idleAlpha = idleAlpha;
        _activeAlpha = activeAlpha;
        _activeAngle = activeAngle;

        _group = GetComponent<CanvasGroup>();
        if (_group == null) _group = gameObject.AddComponent<CanvasGroup>();
        _group.alpha = idleAlpha;
        _group.blocksRaycasts = false;
        _group.interactable = false;
    }

    private void Update()
    {
        if (_eye == null) return;
        if (_group == null) _group = GetComponent<CanvasGroup>();
        if (_group == null) return;

        Vector3 toPanel = transform.position - _eye.position;
        float angle = Vector3.Angle(_eye.forward, toPanel);
        float target = angle <= _activeAngle ? _activeAlpha : _idleAlpha;

        _group.alpha = Mathf.Lerp(_group.alpha, target, Time.deltaTime * _fadeSpeed);
    }
}
