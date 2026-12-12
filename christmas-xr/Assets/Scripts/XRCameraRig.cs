using UnityEngine;

/// <summary>Drives the stereo camera from the OpenXR center-eye pose.</summary>
[DefaultExecutionOrder(-100)]
public class XRCameraRig : MonoBehaviour
{
    /// <summary>True once a valid center-eye pose has been applied at least once.</summary>
    public static bool HasPose { get; private set; }

    private UnityEngine.XR.InputDevice _device;
    private bool _hasDevice;

    private void Update()
    {
        if (!_hasDevice || !_device.isValid)
        {
            _device = UnityEngine.XR.InputDevices.GetDeviceAtXRNode(UnityEngine.XR.XRNode.CenterEye);
            _hasDevice = _device.isValid;
            if (!_hasDevice) return;
        }

        bool hasPosition = _device.TryGetFeatureValue(UnityEngine.XR.CommonUsages.centerEyePosition, out Vector3 position);
        if (hasPosition)
        {
            transform.localPosition = position;
        }

        bool hasRotation = _device.TryGetFeatureValue(UnityEngine.XR.CommonUsages.centerEyeRotation, out Quaternion rotation);
        if (hasRotation)
        {
            transform.localRotation = rotation;
        }

        // Some runtimes report an identity pose (eye at 0,0,0) before tracking is live.
        // Only treat the rig as ready once a plausible eye height is available.
        HasPose = hasPosition && hasRotation && position.y > 0.2f;
    }
}
