using System.Collections.Generic;
using UnityEngine;
using UnityEngine.UI;

/// <summary>Keeps the floating HUD and the wish panel in sync.</summary>
public class HudController : MonoBehaviour
{
    private Text _counter;
    private Text _message;
    private Text _wishList;
    private readonly List<string> _wishes = new List<string>();
    private int _total;

    public void Initialize(Text counter, Text message, int total)
    {
        _counter = counter;
        _message = message;
        _total = total;
        UpdateCounter();
    }

    public void AttachWishList(Text wishList)
    {
        _wishList = wishList;
        RefreshWishList();
    }

    public void GiftOpened(string wish)
    {
        _wishes.Add(wish);
        UpdateCounter();

        if (_message != null)
        {
            _message.text = wish;
        }

        RefreshWishList();
    }

    private void UpdateCounter()
    {
        if (_counter == null) return;
        _counter.text = $"已拆礼物 Gifts  {_wishes.Count} / {_total}";
    }

    private void RefreshWishList()
    {
        if (_wishList == null) return;

        if (_wishes.Count == 0)
        {
            _wishList.text = "还没有拆开礼物。\nNo gifts opened yet.";
            return;
        }

        var builder = new System.Text.StringBuilder();
        for (int i = 0; i < _wishes.Count; i++)
        {
            builder.Append(i + 1).Append("  ").Append(_wishes[i]).Append('\n');
        }
        _wishList.text = builder.ToString();
    }
}
