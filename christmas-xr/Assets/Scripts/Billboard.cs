using UnityEngine;

/// <summary>Keeps a label facing the viewer.</summary>
public class Billboard : MonoBehaviour
{
    private Transform _eye;

    private void LateUpdate()
    {
        if (_eye == null)
        {
            var camera = Camera.main;
            if (camera == null) return;
            _eye = camera.transform;
        }

        Vector3 direction = transform.position - _eye.position;
        direction.y *= 0.35f;
        if (direction.sqrMagnitude < 0.0001f) return;
        transform.rotation = Quaternion.LookRotation(direction);
    }
}
