using System.Collections.Generic;
using UnityEngine;
using UnityEngine.XR;
using UnityEngine.XR.Hands;

/// <summary>Lets the user pinch an opened toy and drag it around the snow house.</summary>
public class ToyHandDragger : MonoBehaviour
{
    private const float PinchDistance = 0.050f;

    private XRHandSubsystem _subsystem;
    private readonly List<XRHandSubsystem> _subsystems = new List<XRHandSubsystem>();
    private bool _dragging;
    private Handedness _dragHand;
    private Transform _toy;
    private bool _controllerDrag;
    private XRNode _controllerNode;
    private bool _prevGripLeft;
    private bool _prevGripRight;

    public bool IsDragging => _dragging;

    private void Update()
    {
        UpdateControllerDrag();
    }

    private void Start()
    {
        SubsystemManager.GetSubsystems(_subsystems);
        foreach (var subsystem in _subsystems)
        {
            if (!subsystem.running) continue;
            _subsystem = subsystem;
            _subsystem.updatedHands += OnUpdatedHands;
            Debug.Log("HAND_DRAG_READY");
            break;
        }
        if (_subsystem == null) Debug.Log("HAND_DRAG_NO_SUBSYSTEM");
    }

    private void OnDestroy()
    {
        if (_subsystem != null) _subsystem.updatedHands -= OnUpdatedHands;
    }

    private void OnUpdatedHands(XRHandSubsystem subsystem,
        XRHandSubsystem.UpdateSuccessFlags flags, XRHandSubsystem.UpdateType type)
    {
        if (type != XRHandSubsystem.UpdateType.Dynamic) return;

        TryHandleHand(subsystem.leftHand, Handedness.Left);
        TryHandleHand(subsystem.rightHand, Handedness.Right);
    }

    private void TryHandleHand(XRHand hand, Handedness handedness)
    {
        if (_controllerDrag) return;
        if (!hand.isTracked) return;
        if (_dragging && handedness != _dragHand) return;

        var thumb = hand.GetJoint(XRHandJointID.ThumbTip);
        var index = hand.GetJoint(XRHandJointID.IndexTip);
        if (!thumb.TryGetPose(out Pose thumbPose) || !index.TryGetPose(out Pose indexPose)) return;

        Vector3 pinchPoint = (thumbPose.position + indexPose.position) * 0.5f;
        bool pinching = Vector3.Distance(thumbPose.position, indexPose.position) < PinchDistance;

        if (!pinching)
        {
            if (_dragging && handedness == _dragHand) EndDrag();
            return;
        }

        if (_dragging)
        {
            _toy.position = ClampToComfort(pinchPoint);
            return;
        }

        var nearest = FindNearestOpenToy(pinchPoint);
        if (nearest == null) return;

        _dragging = true;
        _dragHand = handedness;
        _toy = nearest;
        _toy.position = ClampToComfort(pinchPoint);
        Debug.Log($"HAND_DRAG_START {_toy.name} hand={handedness}");
    }

    private void UpdateControllerDrag()
    {
        bool leftGrip = false;
        bool rightGrip = false;
        bool leftTrigger = false;
        bool rightTrigger = false;
        var leftDevice = InputDevices.GetDeviceAtXRNode(XRNode.LeftHand);
        var rightDevice = InputDevices.GetDeviceAtXRNode(XRNode.RightHand);
        if (leftDevice.isValid)
        {
            leftDevice.TryGetFeatureValue(CommonUsages.gripButton, out leftGrip);
            leftDevice.TryGetFeatureValue(CommonUsages.triggerButton, out leftTrigger);
        }
        if (rightDevice.isValid)
        {
            rightDevice.TryGetFeatureValue(CommonUsages.gripButton, out rightGrip);
            rightDevice.TryGetFeatureValue(CommonUsages.triggerButton, out rightTrigger);
        }
        bool left = leftGrip || leftTrigger;
        bool right = rightGrip || rightTrigger;

        if (_controllerDrag)
        {
            var device = InputDevices.GetDeviceAtXRNode(_controllerNode);
            if (device.isValid && device.TryGetFeatureValue(UnityEngine.XR.CommonUsages.devicePosition, out Vector3 pos) && _toy != null)
            {
                _toy.position = ClampToComfort(pos);
            }
            bool held = _controllerNode == XRNode.LeftHand ? left : right;
            if (!held)
            {
                _controllerDrag = false;
                EndDrag();
            }
            _prevGripLeft = left;
            _prevGripRight = right;
            return;
        }

        if (_dragging)
        {
            _prevGripLeft = left;
            _prevGripRight = right;
            return;
        }

        bool leftPressed = left && !_prevGripLeft;
        bool rightPressed = right && !_prevGripRight;
        _prevGripLeft = left;
        _prevGripRight = right;
        if (!leftPressed && !rightPressed) return;

        var node = leftPressed ? XRNode.LeftHand : XRNode.RightHand;
        var controller = InputDevices.GetDeviceAtXRNode(node);
        if (!controller.isValid || !controller.TryGetFeatureValue(UnityEngine.XR.CommonUsages.devicePosition, out Vector3 controllerPos)) return;
        var nearest = FindNearestOpenToy(controllerPos);
        if (nearest == null) return;

        _controllerDrag = true;
        _controllerNode = node;
        _dragHand = leftPressed ? Handedness.Left : Handedness.Right;
        _dragging = true;
        _toy = nearest;
        _toy.position = ClampToComfort(controllerPos);
        Debug.Log($"HAND_DRAG_START {_toy.name} hand=Controller_{_dragHand}");
    }

    private void EndDrag()
    {
        if (!_dragging) return;
        _dragging = false;
        _controllerDrag = false;
        _toy = null;
        Debug.Log("HAND_DRAG_END");
    }

    private static Transform FindNearestOpenToy(Vector3 point)
    {
        Transform nearest = null;
        float best = float.MaxValue;
        foreach (var gift in Gift.All)
        {
            if (!gift.Opened || gift.Toy == null || !gift.Toy.activeInHierarchy) continue;
            float distance = Vector3.Distance(gift.Toy.transform.position, point);
            if (distance < best)
            {
                best = distance;
                nearest = gift.Toy.transform;
            }
        }
        return nearest;
    }

    private static Vector3 ClampToComfort(Vector3 p)
    {
        p.x = Mathf.Clamp(p.x, -0.50f, 0.50f);
        p.y = Mathf.Clamp(p.y, 0.80f, 1.50f);
        p.z = Mathf.Clamp(p.z, 0.55f, 1.20f);
        return p;
    }
}
