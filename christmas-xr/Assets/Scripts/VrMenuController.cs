using System;
using System.Collections.Generic;
using UnityEngine;
using UnityEngine.InputSystem;
using UnityEngine.SceneManagement;
using UnityEngine.UI;
using UnityEngine.XR;

/// <summary>
/// World-space VR menu. Press B/Y to toggle it; gaze at an option for 0.65s to confirm.
/// </summary>
public class VrMenuController : MonoBehaviour
{
    private const float DwellSeconds = 0.65f;
    private const float SphereRadius = 0.035f;
    private const float MaxDistance = 4f;

    private class MenuOption
    {
        public GameObject Root;
        public Image Background;
        public Text Label;
        public Action Action;
        public Color NormalColor;
        public Color FocusColor;
    }

    private Camera _eye;
    private Font _font;
    private GameObject _panel;
    private readonly List<MenuOption> _options = new List<MenuOption>();
    private readonly Dictionary<Collider, MenuOption> _colliderMap = new Dictionary<Collider, MenuOption>();
    private MenuOption _focused;
    private float _dwell;
    private bool _prevSecondaryLeft;
    private bool _prevSecondaryRight;

    public bool IsOpen { get; private set; }

    public void Initialize(Camera eyeCamera, Font font)
    {
        _eye = eyeCamera;
        _font = font;
        BuildPanel();
        Debug.Log("VR_MENU_READY");
    }

    private void Update()
    {
        if (Keyboard.current != null && Keyboard.current.escapeKey.wasPressedThisFrame)
        {
            Toggle();
            return;
        }
        if (Gamepad.current != null && Gamepad.current.buttonNorth.wasPressedThisFrame)
        {
            Toggle();
            return;
        }

        bool leftPressed = false;
        bool rightPressed = false;
        var leftHand = InputDevices.GetDeviceAtXRNode(XRNode.LeftHand);
        var rightHand = InputDevices.GetDeviceAtXRNode(XRNode.RightHand);
        if (leftHand.isValid) leftHand.TryGetFeatureValue(UnityEngine.XR.CommonUsages.secondaryButton, out leftPressed);
        if (rightHand.isValid) rightHand.TryGetFeatureValue(UnityEngine.XR.CommonUsages.secondaryButton, out rightPressed);

        var leftController = UnityEngine.InputSystem.XR.XRController.leftHand;
        var rightController = UnityEngine.InputSystem.XR.XRController.rightHand;
        bool leftIs = leftController?.secondaryButton?.isPressed ?? false;
        bool rightIs = rightController?.secondaryButton?.isPressed ?? false;
        if (leftIs && !leftPressed) Debug.Log("VR_MENU_BTN legacy=False inputSystem=True hand=Left");
        if (rightIs && !rightPressed) Debug.Log("VR_MENU_BTN legacy=False inputSystem=True hand=Right");
        leftPressed |= leftIs;
        rightPressed |= rightIs;

        if ((leftPressed && !_prevSecondaryLeft) || (rightPressed && !_prevSecondaryRight))
        {
            _prevSecondaryLeft = leftPressed;
            _prevSecondaryRight = rightPressed;
            Toggle();
            return;
        }
        _prevSecondaryLeft = leftPressed;
        _prevSecondaryRight = rightPressed;

        if (!IsOpen || _eye == null || _panel == null) return;

        var toPanel = _panel.transform.position - _eye.transform.position;
        if (toPanel.sqrMagnitude > 0.001f)
        {
            _panel.transform.rotation = Quaternion.LookRotation(toPanel, Vector3.up);
        }

        MenuOption hit = null;
        var ray = new Ray(_eye.transform.position, _eye.transform.forward);
        if (Physics.SphereCast(ray, SphereRadius, out RaycastHit hitInfo, MaxDistance))
        {
            _colliderMap.TryGetValue(hitInfo.collider, out hit);
        }

        if (hit != _focused)
        {
            SetFocus(_focused, false);
            _focused = hit;
            SetFocus(_focused, true);
            _dwell = 0f;
        }

        if (_focused == null) return;

        _dwell += Time.deltaTime;
        float t = Mathf.Clamp01(_dwell / DwellSeconds);
        _focused.Background.color = Color.Lerp(_focused.NormalColor, _focused.FocusColor, t);

        if (_dwell >= DwellSeconds)
        {
            Debug.Log($"VR_MENU_SELECT {_focused.Label.text}");
            _focused.Action?.Invoke();
            _dwell = 0f;
        }
    }

    public void Toggle()
    {
        if (IsOpen) Close(); else Open();
    }

    public void Open()
    {
        if (_panel == null || _eye == null) return;
        var position = _eye.transform.position + _eye.transform.forward * 1.35f;
        position.y = _eye.transform.position.y - 0.10f;
        _panel.transform.position = position;
        var toPanel = position - _eye.transform.position;
        _panel.transform.rotation = Quaternion.LookRotation(toPanel, Vector3.up);
        _panel.SetActive(true);
        IsOpen = true;
        _focused = null;
        _dwell = 0f;
        foreach (var option in _options) SetFocus(option, false);
        Debug.Log("VR_MENU_OPEN");
    }

    public void Close()
    {
        if (_panel != null) _panel.SetActive(false);
        IsOpen = false;
        _focused = null;
        _dwell = 0f;
        Debug.Log("VR_MENU_CLOSE");
    }

    private static void SetFocus(MenuOption option, bool focused)
    {
        if (option == null) return;
        option.Background.color = focused ? option.FocusColor : option.NormalColor;
        option.Label.color = focused
            ? new Color(1f, 0.95f, 0.72f, 1f)
            : new Color(0.90f, 0.92f, 0.95f, 0.95f);
    }

    private void BuildPanel()
    {
        _panel = new GameObject("VR Menu");
        _panel.transform.localScale = Vector3.one * 0.001f;
        var canvas = _panel.AddComponent<Canvas>();
        canvas.renderMode = RenderMode.WorldSpace;
        canvas.GetComponent<RectTransform>().sizeDelta = new Vector2(460f, 360f);
        _panel.AddComponent<CanvasScaler>();
        _panel.AddComponent<GraphicRaycaster>();

        AddPanel(_panel.transform, new Vector2(460f, 360f), Vector2.zero,
            new Color(0.03f, 0.07f, 0.11f, 0.92f));
        CreateText(_panel.transform, "圣诞雪屋 · 菜单", 30, FontStyle.Normal,
            new Vector2(400f, 44f), new Vector2(0f, 140f), new Color(1f, 0.84f, 0.42f, 1f));
        CreateText(_panel.transform, "注视选项 0.65 秒确认 · 按 B / Y 开关菜单", 18, FontStyle.Normal,
            new Vector2(420f, 30f), new Vector2(0f, -150f), new Color(0.78f, 0.82f, 0.88f, 0.88f));

        CreateOption("继续游戏", new Vector2(0f, 70f), Close);
        CreateOption("重新开始", new Vector2(0f, 0f), Restart);
        CreateOption("退出游戏", new Vector2(0f, -70f), Quit);

        _panel.SetActive(false);
    }

    private void CreateOption(string label, Vector2 position, Action action)
    {
        var optionObject = new GameObject("Menu Option " + label);
        optionObject.transform.SetParent(_panel.transform, false);
        var rect = optionObject.AddComponent<RectTransform>();
        rect.sizeDelta = new Vector2(400f, 62f);
        rect.anchoredPosition = position;

        var image = optionObject.AddComponent<Image>();
        var normal = new Color(0.10f, 0.18f, 0.26f, 0.96f);
        image.color = normal;

        var collider = optionObject.AddComponent<BoxCollider>();
        collider.size = new Vector3(400f, 62f, 12f);

        var textObject = new GameObject("Label");
        textObject.transform.SetParent(optionObject.transform, false);
        var textRect = textObject.AddComponent<RectTransform>();
        textRect.sizeDelta = new Vector2(380f, 52f);
        var text = textObject.AddComponent<Text>();
        text.font = _font;
        text.fontSize = 24;
        text.text = label;
        text.alignment = TextAnchor.MiddleCenter;
        text.color = new Color(0.90f, 0.92f, 0.95f, 0.95f);
        text.raycastTarget = false;

        var option = new MenuOption
        {
            Root = optionObject,
            Background = image,
            Label = text,
            Action = action,
            NormalColor = normal,
            FocusColor = new Color(0.20f, 0.42f, 0.58f, 1f),
        };
        _options.Add(option);
        _colliderMap[collider] = option;
    }

    private static void AddPanel(Transform parent, Vector2 size, Vector2 position, Color color)
    {
        var panel = new GameObject("Menu Background");
        panel.transform.SetParent(parent, false);
        var rect = panel.AddComponent<RectTransform>();
        rect.sizeDelta = size;
        rect.anchoredPosition = position;
        var image = panel.AddComponent<Image>();
        image.color = color;
        image.raycastTarget = false;
    }

    private void CreateText(Transform parent, string content, int fontSize, FontStyle style,
        Vector2 size, Vector2 position, Color color)
    {
        var textObject = new GameObject("Menu Text");
        textObject.transform.SetParent(parent, false);
        var rect = textObject.AddComponent<RectTransform>();
        rect.sizeDelta = size;
        rect.anchoredPosition = position;
        var text = textObject.AddComponent<Text>();
        text.font = _font;
        text.fontSize = fontSize;
        text.fontStyle = style;
        text.text = content;
        text.color = color;
        text.alignment = TextAnchor.MiddleCenter;
        text.raycastTarget = false;
    }

    private static void Restart()
    {
        SceneManager.LoadScene(SceneManager.GetActiveScene().buildIndex);
    }

    private static void Quit()
    {
        Application.Quit();
#if UNITY_EDITOR
        UnityEditor.EditorApplication.isPlaying = false;
#endif
    }
}
