using System.Collections.Generic;
using UnityEngine;
using UnityEngine.UI;

/// <summary>Keeps the floating HUD and the wish panel in sync.</summary>
public class HudController : MonoBehaviour
{
    private Text _counter;
    private Text _message;
    private Text _wishList;
    private Camera _camera;
    private Font _font;
    private readonly List<string> _wishes = new List<string>();
    private int _total;

    public void Initialize(Text counter, Text message, int total)
    {
        _counter = counter;
        _message = message;
        _total = total;
        UpdateCounter();
    }

    /// <summary>Enables diegetic wish labels that appear above the opened gift.</summary>
    public void SetBubbleContext(Camera eyeCamera, Font font)
    {
        _camera = eyeCamera;
        _font = font;
    }

    public void AttachWishList(Text wishList)
    {
        _wishList = wishList;
        RefreshWishList();
    }

    public void GiftOpened(string wish, Vector3 worldPosition)
    {
        _wishes.Add(wish);
        UpdateCounter();

        if (_message != null)
        {
            _message.text = wish;
        }

        SpawnBubble(wish, worldPosition);
        RefreshWishList();
    }

    private void SpawnBubble(string wish, Vector3 worldPosition)
    {
        if (_camera == null || _font == null) return;

        var bubbleObject = new GameObject("Wish Bubble");
        bubbleObject.transform.position = worldPosition + Vector3.up * 0.22f;
        var bubble = bubbleObject.AddComponent<WishBubble>();
        bubble.Initialize(wish, _font, _camera);
    }

    private void UpdateCounter()
    {
        if (_counter == null) return;
        _counter.text = $"已拆礼物  {_wishes.Count} / {_total}";
    }

    private void RefreshWishList()
    {
        if (_wishList == null) return;

        if (_wishes.Count == 0)
        {
            _wishList.text = "还没有拆开礼物";
            return;
        }

        var builder = new System.Text.StringBuilder();
        for (int i = 0; i < _wishes.Count; i++)
        {
            builder.Append("· ").Append(_wishes[i]).Append('\n');
        }
        _wishList.text = builder.ToString();
    }
}
