"""A railway signal link: eight levers in the signal box work eight signals up the line, over two wires and the supply's pair.

SEND starts the box's clock, which sends the levers' positions one after another, the clock on one wire
and a bit on the other, and stops by itself after eight. The post shifts them in unseen, and shows all
eight at once when the clock pauses. Until something is sent, every signal is at danger.
"""
from pcb import Board
from schematic import Schematic

FOUR = ('gnd', 'vcc')


def levers():
    b = Board('Link levers', 5, 2)
    for i in range(4):
        b.part('SLIDE_SWITCH', [None, f'l{i}', 'vcc'], at=(2 + 4 * i, 5, 3))
        b.r('10k', f'l{i}', 'gnd')
        b.outs(f'l{i}')
    b.power()
    return b


def send():
    b = Board('Link send', 5, 1)
    b.part('BUTTON', ['vcc', 'send'], at=(7, 5, 0))
    b.label(7, 5, 'SEND')
    b.led('yellow', 'l', 'gnd', at=(7, 12, 0))
    b.r('330', 'sending', 'l')
    b.r('10k', 'send', 'gnd')
    b.outs('send')
    b.ins('sending')
    b.power()
    return b


def sender():
    """A latch that SEND sets and the eighth beat clears; the clock runs, and the register shifts, while it is set."""
    b = Board('Link sender', 5, 4, FOUR)
    b.part('OSCILLATOR_COUNTER', {'RS': 'rs', 'RTC': 'rtc', 'CTC': 'ck', 'RST': 'idle', 'Q4': 'eight',
                                  **{f'Q{i}': None for i in (5, 6, 7, 8, 9, 10, 12, 13, 14)}})
    b.r('1M', 'rs', 'x')
    b.r('82k', 'rtc', 'x')
    b.c('1u', 'ck', 'x')
    b.part('QUAD_NOR', {'1A': 'send', '1B': 'sending', '1Y': 'idle', '2A': 'idle', '2B': 'end', '2Y': 'sending',
                        '3A': 'ck', '3B': 'idle', '3Y': 'shift', '4A': 'gnd', '4B': 'gnd', '4Y': None})
    b.d('eight', 'end')
    b.c('1u', 'vcc', 'end')
    b.r('100k', 'end', 'gnd')
    b.part('PARALLEL_LOAD_REGISTER', {'/LD': 'sending', 'CLK': 'shift', 'INH': 'gnd', 'SER': 'gnd', 'QH': 'data', '/QH': None,
                                      **{c: f'l{i}' for i, c in enumerate('ABCDEFGH')}})
    b.ins('send', *(f'l{i}' for i in range(8)))
    b.outs('ck', 'data', 'sending')
    b.power()
    return b


def receiver():
    b = Board('Link receiver', 5, 4, FOUR)
    b.part('SHIFT_REGISTER_8', {'SER': 'data', 'SRCLK': 'ck', 'RCLK': 'pause', '/OE': 'gnd', '/CLR': 'on', "QH'": None,
                                **{f'Q{c}': f's{i}' for i, c in enumerate('ABCDEFGH')}})
    b.part('HEX_SCHMITT', {'1A': 'c', '1Y': 'pause', **{f'{i}A': 'gnd' for i in range(2, 7)}, **{f'{i}Y': None for i in range(2, 7)}})
    b.d('ck', 'c')
    b.part('ELECTROLYTIC', ['c', 'gnd'], '4.7u')
    b.r('100k', 'c', 'gnd')
    b.r('100k', 'vcc', 'on')
    b.part('ELECTROLYTIC', ['on', 'gnd'], '4.7u')
    b.ins('ck', 'data')
    b.outs(*(f's{i}' for i in range(8)))
    b.power()
    return b


def signal():
    """Red until its lever is thrown, then green."""
    b = Board('Link signal', 5, 2)
    b.led('red', 'lr', 'gnd', at=(7, 3, 0))
    b.led('green', 'lg', 'gnd', at=(7, 8, 0))
    b.part('PNP', {'B': 'b', 'C': 'r', 'E': 'vcc'}, 200)
    b.r('22k', 's', 'b')
    b.r('330', 'r', 'lr')
    b.r('330', 's', 'lg')
    b.ins('s')
    b.power()
    return b


def machine(m):
    for k, n in enumerate(('low', 'high')):
        m.board(n, 'levers', [(3 + 4 * i, 9, 0, 1.7, str(1 + i + 4 * k)) for i in range(4)])
    m.board('sender', 'sender')
    m.board('receiver', 'receiver')
    for k, n in enumerate(('low', 'high')):
        for i in range(4):
            m.net(f'{n}.L{i}', f'sender.L{i + 4 * k}')
    for i in range(8):
        m.board(f'signal{i + 1}', 'signal', [(8, 13, 0, 2.2, str(i + 1))])
        m.net(f'receiver.S{i}', f'signal{i + 1}.S')
    m.board('send', 'send')
    m.net('send.SEND', 'sender.SEND')
    m.net('sender.SENDING', 'send.SENDING')
    m.net('sender.CK', 'receiver.CK')
    m.net('sender.DATA', 'receiver.DATA')


def schematic(m):
    """The signal box, and eight blocks away the signals, on a case that stands on girders over the line."""
    s = Schematic.cased('link', m, (('*', 'low', 'high'), ('|', 'send', '')), 'railway', 'create:railway_casing', at=(14, 0, 0),
                        size=(19, 7, 4))
    s.board('sender', m.text('sender'), s.cell())
    s.cabinet(0, 3, 1, 5, 6, 3, wall='create:railway_casing')
    for x in (0, 5):
        s.fill(x, 0, 2, x, 2, 2, 'create:metal_girder', axis='y', bottom=True, top=True, x=False, z=False, waterlogged=False)
    for i in range(8):
        s.board(f'signal{i + 1}', m.text(f'signal{i + 1}'), (4 - i % 4, 5 - i // 4, 0), cover='railway')
    s.board('receiver', m.text('receiver'), (3, 4, 2))
    s.wire_machine(m)
    s.net('ps.+', 'pilot.+')
    s.net('ps.-', 'pilot.-')

    def shows(*green):
        for i in range(1, 9):
            s.level(f'signal{i}.S', *((3, 6) if i in green else (-1, 1)), 100)
    s.use(s.lever)
    s.wait(30)
    shows()
    for n in (1, 6, 8):
        s.turn_to('low' if n < 5 else 'high', m.part('low', 'SL', (n - 1) % 4), 1)
    s.wait(20)
    shows()
    s.key('send', 'SEND')
    s.level('signal1.S', 3, 6, 100)
    shows(1, 6, 8)
    s.wait(20)
    for n, on in ((1, 0), (3, 1)):
        s.turn_to('low', m.part('low', 'SL', n - 1), on)
    s.wait(10)
    s.key('send', 'SEND')
    s.level('signal3.S', 3, 6, 100)
    shows(3, 6, 8)
    return s
