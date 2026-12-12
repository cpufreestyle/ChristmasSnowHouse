using UnityEngine;

/// <summary>Gentle vertical bobbing for the tree star.</summary>
public class StarBob : MonoBehaviour
{
    private Vector3 _origin;
    private float _phase;

    private void Start()
    {
        _origin = transform.localPosition;
        _phase = Random.value * Mathf.PI * 2f;
    }

    private void Update()
    {
        float offset = Mathf.Sin(Time.time * 1.6f + _phase) * 0.03f;
        transform.localPosition = _origin + new Vector3(0f, offset, 0f);
    }
}
