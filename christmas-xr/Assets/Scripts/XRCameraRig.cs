using UnityEngine;

/// <summary>Drives the stereo camera from the OpenXR center-eye pose.</summary>
[DefaultExecutionOrder(-100)]
public class XRCameraRig : MonoBehaviour
{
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

        if (_device.TryGetFeatureValue(UnityEngine.XR.CommonUsages.centerEyePosition, out Vector3 position))
        {
            transform.localPosition = position;
        }

        if (_device.TryGetFeatureValue(UnityEngine.XR.CommonUsages.centerEyeRotation, out Quaternion rotation))
        {
            transform.localRotation = rotation;
        }
    }
}
