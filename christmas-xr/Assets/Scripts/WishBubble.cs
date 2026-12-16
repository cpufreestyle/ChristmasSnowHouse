using UnityEngine;

/// <summary>
/// A short-lived wish label that floats above the gift that was just opened.
/// Keeps feedback inside the scene instead of pushing it into a HUD.
/// </summary>
public class WishBubble : MonoBehaviour
{
    private const float Lifetime = 5.5f;

    private TextMesh _text;
    private Camera _camera;
    private float _age;
    private Color _baseColor = new Color(1f, 0.90f, 0.68f, 1f);
    private Vector3 _origin;

    public void Initialize(string content, Font font, Camera camera)
    {
        _camera = camera;
        _origin = transform.position;

        _text = gameObject.AddComponent<TextMesh>();
        _text.text = content;
        _text.font = font;
        _text.fontSize = 64;
        _text.characterSize = 0.006f;
        _text.anchor = TextAnchor.MiddleCenter;
        _text.alignment = TextAlignment.Center;
        _text.color = new Color(_baseColor.r, _baseColor.g, _baseColor.b, 0f);

        gameObject.AddComponent<Billboard>();
    }

    private void Update()
    {
        _age += Time.deltaTime;

        float alpha;
        if (_age < 0.4f) alpha = _age / 0.4f;
        else if (_age > Lifetime - 1.2f) alpha = Mathf.Clamp01((Lifetime - _age) / 1.2f);
        else alpha = 1f;

        if (_text != null)
        {
            _text.color = new Color(_baseColor.r, _baseColor.g, _baseColor.b, alpha * 0.95f);
        }

        transform.position = _origin + Vector3.up * (_age * 0.02f);

        if (_age >= Lifetime)
        {
            Destroy(gameObject);
        }
    }
}
