"""Writes Minecraft's binary tags: dict, list, str, bool (byte), int, float (double), Ints (int array), bytes, Float."""
import gzip
import struct


class Ints(list):
    pass


class Float(float):
    pass


def _kind(v):
    if isinstance(v, bool):
        return 1
    if isinstance(v, int):
        return 3
    if isinstance(v, Float):
        return 5
    if isinstance(v, float):
        return 6
    if isinstance(v, str):
        return 8
    if isinstance(v, bytes):
        return 7
    if isinstance(v, Ints):
        return 11
    if isinstance(v, (list, tuple)):
        return 9
    if isinstance(v, dict):
        return 10
    raise TypeError(type(v))


def _text(s):
    b = s.encode('utf8')
    return struct.pack('>H', len(b)) + b


def _body(v):
    k = _kind(v)
    if k == 1:
        return struct.pack('>b', v)
    if k == 3:
        return struct.pack('>i', v)
    if k == 5:
        return struct.pack('>f', v)
    if k == 6:
        return struct.pack('>d', v)
    if k == 8:
        return _text(v)
    if k == 7:
        return struct.pack('>i', len(v)) + v
    if k == 11:
        return struct.pack(f'>i{len(v)}i', len(v), *v)
    if k == 9:
        kinds = {_kind(x) for x in v}
        assert len(kinds) < 2, v
        return struct.pack('>bi', kinds.pop() if kinds else 0, len(v)) + b''.join(map(_body, v))
    return b''.join(struct.pack('>b', _kind(x)) + _text(n) + _body(x) for n, x in v.items()) + b'\0'


def save(path, root):
    """The same bytes every time for the same tags (no date in the gzip header)."""
    with open(path, 'wb') as f:
        f.write(gzip.compress(b'\x0a\0\0' + _body(root), 9, mtime=0))
