"""
What the circuit diagrams say in words. For each machine, under '', its heading: how to follow the
signal through the sheet. Then for each of its boards the frame's title, and what that circuit does.
"""

DIGIT = 'The driver turns a number of four bits into the segments that draw it. A resistor for each segment sets its current.'
KEY = 'Each key joins its line to +5V. Let go, the resistor pulls the line back to ground.'
MAINS = ('The optocoupler carries the order across as light, so nothing joins the two sides. '
         'The IGBT then closes the big circuit.')

CAPTIONS = {
    'voltaic16': {
        '': ('Voltaic-16',
             'Start at the four key boards. A digit goes into Entry (X). An operator starts the Clock, and with each of its beats '
            'the Sequencer goes on a step in its program, which sends numbers round the ring: Result (A), Quotient and back. The '
            'Adder works on two digits at once, Operand makes X ready for it, and Sign says whether to add or to take away.'),
        'keys_789': ('Keys 7 8 4 5', 'Diodes write the number of the key on K0 to K3 in binary, and KD says that it is a digit.'),
        'keys_96': ('Keys 9 6 / x', 'Diodes write a digit on K0 to K3 and an operator on O0 to O2. KD and KO say which of them it is.'),
        'keys_3': ('Keys 3 = + -', 'Diodes write a digit on K0 to K3 and an operator on O0 to O2. KD and KO say which of them it is.'),
        'keys_120': ('Keys 1 2 0 C', 'Diodes write the number of the key on K0 to K3 in binary. C pulls QUIET down, and that clears everything.'),
        'keys': ('Keyboard', 'A capacitor and a Schmitt gate make one clean pulse of each press. Two flip-flops remember that a number was typed, and start the work when an operator follows it.'),
        'holds': ('Zero', 'Diodes see whether A holds anything at all, and whether its top digit does.'),
        'entry_lo': ('Entry X, ones and tens', 'Two digits. At a clock each takes over the digit to its right. The last takes the key pressed, or A\'s top digit to turn a result round.'),
        'entry_hi': ('Entry X, upper digits', 'Two digits. At a clock each takes over the digit to its right, the last one that of the board below.'),
        'operation': ('Operator', 'Remembers two operators: the one just pressed, and the one now being worked out.'),
        'sequencer': ('Sequencer', 'The program: a counter says which step it is, and two PROMs say what happens in it and where to go next. A selector looks at the condition the step asks about.'),
        'errors': ('Error', 'A latch keeps ERROR when an answer needs a fifth digit, or a division by nothing would never end.'),
        'drive': ('Driver', 'Counts the four shifts that take a number once round, and clears A when the program or the C key says so.'),
        'sign': ('Sign', 'Keeps the sign of the result. From it and the operator it works out whether the adder adds or takes away. The clock passes through, so that all boards see each beat at once.'),
        'status': ('Status lamps', 'Transistors light the lamp of the operator at work, ERROR and BUSY.'),
        'clock': ('Clock', 'A timer beats from START until the program is through, one to five times a second. The knob is in the way of the charge that sets the pace.'),
        'quotient': ('Quotient Q', 'The three lower digits. The last of them can count up: that is how a division notes how often X went in.'),
        'multiplier': ('Multiplier Q', 'The top digit of Q, kept as its opposite, so that counting up counts it down. SKIP says that X has gone in often enough.'),
        'sign_entry': ('ENTRY lamp', ''),
        'sign_result': ('Minus sign', 'The middle bar of a digit of its own.'),
        'sign_rest': ('REMAINDER lamp', ''),
        'result_lo': ('Result A, ones and tens', 'Two digits. At a clock they take the sum, or while /SH is low the digit to their right.'),
        'result_hi': ('Result A, upper digits', 'Two digits. At a clock they take the sum, or while /SH is low the digit to their right.'),
        'operand_lo': ('Operand, ones and tens', 'Makes X ready for the adder. To add, each digit goes in six too large; to take away, as 15 less the digit.'),
        'operand_hi': ('Operand, upper digits', 'Makes X ready for the adder. To add, each digit goes in six too large; to take away, as 15 less the digit.'),
        'adder_lo': ('Adder, ones and tens', 'Two binary adders. A digit that gave no carry is six too large, and the PROM behind it takes the six off.'),
        'adder_hi': ('Adder, upper digits', 'Two binary adders. A digit that gave no carry is six too large, and the PROM behind it takes the six off.'),
        **{f'{a}{i}': (f'{b}, {c}', DIGIT) for a, b in (('entry', 'Entry'), ('result', 'Result'), ('rest', 'Remainder'))
           for i, c in enumerate(('ones', 'tens', 'hundreds', 'thousands'))},
    },
    'crossing': {
        '': ('Pedestrian crossing',
             'Start at the Button. Clock remembers the press and gives the beats, Steps counts them and says which lamps belong to '
            'each step, and Lamps switches the lamps to ground.'),
        'button': ('Button', 'The key at the kerb, and the lamp that says WAIT.'),
        'clock': ('Clock and request', 'A timer beats the seconds. A flip-flop remembers the key, and forgets it as the walking starts.'),
        'steps': ('Steps', 'The counter has ten outputs, of which one is high. OR gates gather the steps that belong to one lamp.'),
        'lamps': ('Lamp switches', 'Seven Darlingtons in one chip. Red is on whenever neither green nor the first amber is.'),
    },
    'quiz': {
        '': ('Quiz podiums',
             'Start at the four podiums. A key pulls its line low, the Latch takes it and shuts itself, and that line goes to the '
            "winner's lamp, to the horn, and to Number, which turns it into a digit for the desk."),
        **{f'podium{i}': (f'Podium {i}', 'The key pulls its line to ground. The lamp lights when the latch pulls its line low.') for i in range(1, 5)},
        'desk': ('Desk', 'The NEXT key opens the latch for a new round.'),
        'digit': ('Winner', DIGIT),
        'horn': ('Horn', 'Two timers in one chip. One says for how long, and it lets the other make the beeps.'),
        'first': ('Latch', 'It lets the four lines through until one of its own outputs goes low. That shuts it, and nobody else gets in.'),
        'number': ('Number', 'The encoder gives the number of the highest line that is low, as three bits.'),
    },
    'vault': {
        '': ('Strongroom with a code lock',
             'Start at the keys: each has a wire of its own. Lock looks only at the key that is right next, and counts. Guard '
            'opens the door, counts the mistakes, and shuts the keys off after the third.'),
        'keys_low': ('Keys 1 to 6', 'Each key joins its line to +5V, and through its diode it pulls ANY up too.'),
        'keys_high': ('Keys 7 to 0', 'Each key joins its line to +5V, and through its diode it pulls ANY up too.'),
        'status': ('Status', 'The lamps OPEN, LOCKED and ALARM, and the buzzer.'),
        'lock': ('Lock', 'The counter knows how many digits were right. The selector looks at the one key that is right for this step. S1 to S4 are the code.'),
        'guard': ('Guard', 'Two timers in one chip hold the door open and the keys shut. A Johnson counter counts the wrong tries.'),
    },
    'stopwatch': {
        '': ('Stopwatch',
             'Start at the Keys. Brain turns each press into on or off and beats ten times a second while it runs. The beats go '
            'through four counters in a chain, and a digit shows each of them.'),
        'keys': ('Keys', KEY),
        'brain': ('Brain', 'Two flip-flops that turn over at each press, one for START and one for LAP. The timer gives ten beats a second while the first is set.'),
        'low': ('Tenths and seconds', 'Two decade counters. When the first goes from 9 back to 0, the second counts one.'),
        'high': ('Tens of seconds and minutes', 'Two decade counters. Two diodes clear the first of them at six: 59 seconds, then 0.'),
        'digit_t': ('Tenths', DIGIT + ' While HOLD is high it keeps the number it has.'),
        'digit_s': ('Seconds', DIGIT + ' While HOLD is high it keeps the number it has.'),
        'digit_h': ('Tens of seconds', DIGIT + ' While HOLD is high it keeps the number it has.'),
        'digit_m': ('Minutes', DIGIT + ' While HOLD is high it keeps the number it has.'),
    },
    'slots': {
        '': ('Slot machine',
             'Start at the Handle. Times makes three pulses of the press, one for each reel. Judge compares the reels when they '
            'stand still, Cashier pays, and Winner holds its lamps until the next spin.'),
        'handle': ('Handle', 'The SPIN key.'),
        'times': ('Times', 'The press charges three capacitors, and each keeps its reel running until it has drained to where the slow wave stands. When you press decides how long.'),
        'reel1': ('Reel 1', 'A Schmitt gate that feeds itself through a resistor swings until STOP comes, and a counter counts the swings.'),
        'reel2': ('Reel 2', 'A Schmitt gate that feeds itself through a resistor swings until STOP comes, and a counter counts the swings.'),
        'reel3': ('Reel 3', 'A Schmitt gate that feeds itself through a resistor swings until STOP comes, and a counter counts the swings.'),
        'digit1': ('Digit 1', DIGIT), 'digit2': ('Digit 2', DIGIT), 'digit3': ('Digit 3', DIGIT),
        'judge': ('Judge', 'Two comparators of numbers: is the first reel like the second, and the second like the third?'),
        'cashier': ('Cashier', 'Waits for the last reel, then says how long to pay, and gives the coins one by one.'),
        'winner': ('Winner', 'A win fires the thyristor. It then holds its lamps by itself, until the next spin takes the current away.'),
    },
    'alarm': {
        '': ('Burglar alarm',
             'Start at the two sensors. Each closes a loop that Loops watches from both sides. A loop that trips fires its thyristor '
            'in Zone lamps, and that starts the Siren and sets the Memory.'),
        'zone1': ('Sensor at the mat', 'A resistor sits beside the sensor. Redstone closes the reed across it; a cut wire opens the loop. Either way the voltage moves.'),
        'zone2': ('Sensor at the box', 'A resistor sits beside the sensor. Redstone closes the reed across it; a cut wire opens the loop. Either way the voltage moves.'),
        'loops': ('Loops', 'Each loop rests at half the supply. Two comparators watch it: one trips when it is too high, the other when it is too low.'),
        'arm': ('Switch', 'Turns on FEED, which the thyristors of the zone lamps live on. Off, they forget.'),
        'zones': ('Zone lamps', 'One pulse fires a thyristor, and it holds its lamp by itself for as long as FEED lasts.'),
        'siren': ('Siren', 'A timer turns the Darlington on once a second: two buzzers, and the lamp on the roof.'),
        'memory': ('Memory', 'Two diodes feed the latch from the supply or from the coin cell, whichever is higher, so it remembers through a power cut. CLEAR empties it.'),
    },
    'weather': {
        '': ('Weather station',
             'Start at the Sensors: a voltage for the warmth, and one for the light. Each bar turns its voltage into a row of lamps, and '
            'Comfort compares both with fixed voltages.'),
        'sensors': ('Sensors', 'A thermometer, and a phototransistor whose current a diode turns into its logarithm. An op-amp makes each of them larger.'),
        'comfort': ('Comfort', 'Comparators hold the warmth against 10 and 30 degrees, and the light against night. NIGHT goes to redstone.'),
        'bar_warm': ('Warmth', 'Ten comparators in one chip, each a step higher than the last, and a lamp for each.'),
        'bar_light': ('Daylight', 'Ten comparators in one chip, each a step higher than the last, and a lamp for each.'),
    },
    'beats': {
        '': ('Beat box',
             'Start at the Tempo. Steps counts its beats and tells all four tracks which of their eight switches to look at. '
            'What a track finds there goes to its note block.'),
        'tempo': ('Tempo', 'A timer whose speed the knob sets. RUN lets it go.'),
        'steps': ('Steps', 'Counts the beats from 0 to 7, and a lamp shows which step is next.'),
        **{n: (n.capitalize(), 'The multiplexer joins one of its eight switches to the output, and the counter says which.')
           for n in ('drum', 'snare', 'hat', 'bell')},
    },
    'supply': {
        '': ('Bench supply',
             'Start at the 120 V source. Two transformers bring the mains down, a bridge and capacitors make a rough 17 V either side '
            'of ground, and the regulators cut that down to steady voltages.'),
        'plus': ('Upper half', 'Fuse, transformer, bridge and 4,400 µF: about 17 V above ground.'),
        'minus': ('Lower half', 'The same again, with the + of its bridge on ground: about 17 V below it.'),
        'regulators': ('Regulators', '+12 and +5 come from the upper half, +3.3 from the five, and -5 from the lower half.'),
        'adjust': ('Adjustable', 'The regulator keeps 1.25 V between OUT and ADJ, so the knob sets the voltage at OUT. A meter shows it.'),
        'posts': ('Posts', 'What you wire to, each with a lamp. OK compares the five volts with an exact reference.'),
    },
    'packing': {
        '': ('Packing line',
             'Start at the Counter: the Content Observer over the funnel gives it a pulse for each item. When it has as many as Box size '
            'says, it stops the belt for two seconds, and Total counts one box.'),
        'counter': ('Counter', 'A decade counter counts the items, and a comparator says when they are as many as you set. A timer then says FULL for two seconds.'),
        'size': ('Box size', 'A key counts it up to 9, and then back to 0.'),
        'packed': ('Total', 'Two decade counters: one box each time the item counter goes back to nothing.'),
        'light': ('Lamp', 'Green while the belt runs, red while a box is changed. A comparator behind it works the clutch and the Packager.'),
        'drive': ('Motor drive', MAINS),
        'count': ('In the box', DIGIT), 'per': ('To a box', DIGIT), 'tens': ('Boxes, tens', DIGIT), 'units': ('Boxes, ones', DIGIT),
    },
    'link': {
        '': ('Railway signal link',
             'Start at the levers. The Sender takes all eight at once and passes them down one wire, a bit for each beat of the clock. '
            'The Receiver collects them, and shows all eight when the clock pauses.'),
        'low': ('Levers 1 to 4', 'A switch joins its line to +5V. Off, the resistor holds the line at ground.'),
        'high': ('Levers 5 to 8', 'A switch joins its line to +5V. Off, the resistor holds the line at ground.'),
        'send': ('Send key', KEY),
        'sender': ('Sender', 'SEND sets a latch, and the eighth beat clears it. While it is set the clock runs, and the register passes its bits out one by one.'),
        'receiver': ('Receiver', 'The register takes the bits in unseen. When the clock stops, a capacitor runs down and the register shows them all at once.'),
        **{f'signal{i}': (f'Signal {i}', 'Red until its lever is thrown, then green.') for i in range(1, 9)},
    },
    'departures': {
        '': ('Departure board',
             'Start at the Desk. The eight lines D0 to D7 are a bus: everybody is on them, and one at a time may speak. At SET that is '
            'Entry, at LOOK the platform whose key is held.'),
        'desk': ('Desk keys', 'A key for each platform, and one each for the tens and the ones.'),
        'mode': ('Mode', 'The switch from SET to LOOK.'),
        'entry': ('Entry', 'Two counters hold the number made at the desk. The buffer puts it on the bus, and lets go of it at LOOK.'),
        'select': ('Select', 'A decoder turns the platform key into a write line for SET, or a read line for LOOK.'),
        'tens': ('Desk, tens', DIGIT), 'units': ('Desk, ones', DIGIT),
        **{f'platform{i}': (f'Platform {i}', 'Eight flip-flops take the number off the bus as /W comes back up. The transceiver puts it back on the bus while /R is low.') for i in range(1, 5)},
        **{f'name{i}': (f'Name plate {i}', 'A lamp that shows the machine is on.') for i in range(1, 5)},
        **{f'tens{i}': (f'Platform {i}, tens', DIGIT) for i in range(1, 5)},
        **{f'units{i}': (f'Platform {i}, ones', DIGIT) for i in range(1, 5)},
    },
    'theatre': {
        '': ('Theatre sign',
             'Start at the Control. Its timer clocks a shift register, whose seven outputs each switch four bulbs. The register feeds '
            'itself: with one light at a time to chase, or with a mix of its own last bits to sparkle.'),
        'control': ('Control', 'A timer whose pace the knob sets, and the switch from RUN to SPARKLE.'),
        'sequence': ('Sequence', 'At RUN a new light goes in when the last has left. At SPARKLE, one goes in whenever the last two bits differ.'),
        'lights': ('Bulb switches', 'Seven Darlingtons in one chip pull the bulbs to ground, four on each.'),
        **{f'letter{i}': (f'Letter {i + 1}', 'Two lamps that light a letter of the name.') for i in range(7)},
    },
    'hoist': {
        '': ('Goods hoist',
             "Start at the Desk. Logic keeps the direction, and waits for the motor's field to settle before it lets the Drive close the "
            "contactor in the armature's wire. Field sends the field's current one way or the other."),
        'desk': ('Desk', 'Three keys and their lamps.'),
        'logic': ('Logic', "Two latches, each cleared by the other's key. A comparator waits for the field, and another ends the trip."),
        'field': ('Field', 'An H-bridge in a chip: it sends the current through the field one way or the other.'),
        'drive': ('Contactor drive', MAINS),
    },
    'lighthouse': {
        '': ('Lighthouse',
             'Start at the Eye. While it says dark, Pattern beats and looks at one of the eight switches after another. What it finds '
            'there goes to two drives, one for each lamp.'),
        'eye': ('Eye', 'A diode turns the light into its logarithm, so that dusk and noon fit on one knob. The op-amp says dark when it falls below the knob.'),
        'early': ('Beats 1 to 4', 'Four switches. Up is light.'),
        'late': ('Beats 5 to 8', 'Four switches. Up is light.'),
        'pattern': ('Pattern', 'A timer beats and a counter counts. The selector lets the switch of that beat through, for the first half of it.'),
        'drive1': ('Lamp drive 1', MAINS), 'drive2': ('Lamp drive 2', MAINS),
    },
    'organ': {
        '': ('Colour organ',
             'Follow the sound from left to right: microphone, amplifier, then three filters side by side. Each filter answers one range of '
            'notes, and gives its lamp as much as it hears.'),
        'ear': ('Ear', 'A JFET and a transistor make the sound larger. In each filter a transistor feeds two capacitors back on themselves, so it rings at one pitch. '
                'Two diodes keep the peaks on a capacitor, and a Darlington gives the lamp that voltage.'),
    },
    'intercom': {
        '': ('Gatehouse with an intercom',
             'Two stations, wired crosswise: what one says the other hears. Apart from them, CALL goes from the Gate to the Lodge, and OPEN '
            'goes back.'),
        'outside': ('Station outside', 'A carbon microphone, an op-amp that makes ten times more of it, and an amplifier for the speaker. 330 ohms and a big capacitor keep the speaker out of the microphone.'),
        'inside': ('Station inside', 'A carbon microphone, an op-amp that makes ten times more of it, and an amplifier for the speaker. 330 ohms and a big capacitor keep the speaker out of the microphone.'),
        'gate': ('Gate', 'The CALL key, and a green lamp while the door is open.'),
        'lodge': ('Lodge', "The caller's buzzer and lamp, and the OPEN key. Its capacitor holds the Darlington on for some five seconds."),
    },
    'recorder': {
        '': ('Voice recorder',
             'One board and a tape recorder. REC takes the voice to the head, and TAPE brings back the millivolts that the tape makes in it.'),
        'voice': ('Voice', 'The upper half of the op-amp makes the microphone 47 times louder and holds the head at 0.6 mA, the bias it records '
                  'best with. The lower half makes up for the tape, which gives the highs strong and the lows weak. The amplifier drives the speaker.'),
        'blocks': 'The recorder has one head, a coil. Its keys switch that between the two wires. A motor behind it turns the reels.',
    },
    'voltaic65': {
        '': ('Voltaic-65',
             'All boards are on one bus: A0 to A15 say where, D0 to D7 carry a byte, RW says which way, and PHI2 is the beat. While PHI2 is '
             'high, the board at that address answers. The processor reads its program from the Program card and keeps its notes in Memory. '
             'Everything else sits at $8000 to $8FFF, where the Program card pulls /IO low.'),
        'power': ('Power', 'Five volts for the whole bus, with two large capacitors for the moments when many chips switch at once. The meter '
                  'shows the volts, and the TVS diode cuts off what is too much.'),
        'clock': ('Clock', 'The oscillator beats four to twenty thousand times a second, as the knob says. The capacitor holds /RES low for the '
                  'first moment, and so does the button: the processor then starts from the beginning.'),
        'high': ('Lamps A15 to A8', 'Flip-flops hold the upper half of the address for the lamps. They look when SHOW goes up.'),
        'low': ('Lamps A7 to A0', 'The same for the lower half.'),
        'data': ('Lamps D7 to D0', 'The byte on the bus. The counter gives SHOW for all three boards: once every 2048 beats, as an eye can follow.'),
        'processor': ('Processor', 'It has everything that thinks in one chip. Two resistors keep its interrupts quiet until somebody pulls them down.'),
        'memory': ('Memory', '32 KB that forget when the power goes, at $0000 to $7FFF. The gates choose them while A15 is low and PHI2 is high.'),
        'program': ('Program', '24 KB that never forget, at $A000 to $FFFF: BASIC and all that starts with it. The decoder tells the others when they are meant: /IO is low for $8000 to $8FFF, /EXT for $9000 to $9FFF, which is free for boards of your own.'),
        'tape': ('Tape', "The serial port at $8300 turns bytes into a row of bits and back. Going out, a resistor makes a milliamp of them for the "
                 "recorder's head. Coming in, the transistor makes volts of the millivolts that the tape gives."),
        'inputs': ('Inputs', 'Eight switches, and pins that have the last word over them, read at $8200. The reed closes while the board gets redstone.'),
        'outputs': ('Outputs', 'Eight flip-flops keep what was written at $8200, each with its lamp and its pin.'),
        'ps': ('Supply', 'The switch at the door puts five volts on the Power card.'),
        'deck': ('Tape recorder', 'Its one head is a coil. The keys switch it between the two wires, and a motor behind it turns the reels.'),
        'screen': ('Screen', '48 x 32 letters at $8000. Its chip keeps the letters and their colours, and lights the LEDs.'),
        'keys': ('Keyboard', 'The code of the last key at $8100. It pulls /IRQ low when there is one, and STOP pulls /NMI low.'),
    },
    'factory': {
        '': ('Voltaic Works',
             'Two networks with one 0 V. The river feeds +120V and its batteries, and that runs the press, the belts, the lamps and the slow '
             'dynamo that the computer lives on. Steam feeds WORKS and FEEDER for the heavy cells, as soon as the computer gives its dynamo '
             'a field. Every cell has a breaker, a switch, and a resistor bank that lets it start gently, both worked by Redstone Links. The '
             'computer is on a bus of its own, and its three ports are its way out.'),
        'raw left': ('Power, left half', 'Three regulators side by side make five volts of the eight to fifteen that come from the slow dynamo. Large '
                     'capacitors on both sides, and a TVS diode that cuts off what is too much.'),
        'raw right': ('Power, right half', 'The same once more. Two cards share what the screen draws.'),
        'meter': ('Meter Port', 'Display Links write on its 32 lines, METER reads them.'),
        'link': ('Link Port', 'LINK sends on its 16 channels and hears on them: 1 to 4 switch the cells, 5 to 8 say that one is at work.'),
        'stock': ('Stock Port', 'Asks the warehouse for its stock and orders packages from it.'),
        'net': ('Network Port', 'Two wires go out to other computers. What the meters say and what is in stock is on its places 1 to 29, for whoever asks.'),
        'screen': ('Screen', '64 x 48 letters at $8000. Its chip keeps the letters and their colours, and lights the LEDs.'),
        'press breaker': ('Press', 'The switch gives the motor its field first, all of it. Its armature comes in through the bank, whose ohms fall as the '
                          "computer's signal rises, so that the current stays within what the breaker bears."),
        'mixer breaker': ('Mixer', 'A motor for the whisk, and under the basin a heater that melts copper and zinc into brass.'),
        'crusher breaker': ('Crusher', 'A wheel to a motor. One armature is wired the other way round, so the wheels turn towards each other.'),
        'refinery breaker': ('Refinery', 'Copper, iron and zinc leave the anode and settle on the cathode as ingots. The bank sets how fast.'),
        'battery breaker': ('Batteries', 'Ten kilowatts and more when the press starts. The river fills them again. The voltmeter shows the house '
                            'its volts, and the computer reads them there.'),
        'belt breaker': ('Belts', 'The motor starts by itself through the ballast. Once it turns, its own voltage pulls the contactor in, and that takes the ballast away.'),
        'lamp breaker': ('Hall lamps', 'Two rows of six, on one switch.'),
        'hydro dynamo': ('River', 'The first dynamo feeds its own field, and joins the house once its volts can hold the contactor. The second turns ten times '
                         'slower on the same field: fourteen volts for the computer, behind the main switch.'),
        'steam dynamo': ('Steam', "The computer's field: the more redstone, the fewer ohms from the house to the field winding, and the more volts "
                         'the big dynamo makes. One breaker for the mixer and the crusher, one for the refinery.'),
    },
    'taperadio': {
        '': ('Tape radio',
             "Two stations, both the same: follow one's tape to the other's. PLAY goes from the recorder to its Amplifier, SOUND from there "
             "to the Sender, and that throws it out of the aerial on 1.8 million swings a second. The other station's Receiver catches it as "
             'DET, and its Amplifier writes it on the tape over REC. The Switch says who may talk, and when the tape has to wait.'),
        **{f'{n}_{b}': c for n in 'ab' for b, c in {
            'sender': ('Sender', "The quartz makes the JFET swing, and a transistor drives the aerial with it. Another in that one's supply follows the "
                       'tape, so the carrier grows and shrinks with the sound. The relay has all of it off until SEND.'),
            'receiver': ('Receiver', 'Coil and capacitor pick the carrier out, a JFET makes it larger, and two crystals take the sound off it. If it is '
                         'too strong the PNP opens the other JFET, which lets some of it out to the side. The relay takes the aerial away while this station sends.'),
            'sound': ('Amplifier', "Playing, two transistors make 40 times more of the head's millivolts, and a capacitor adds them up to what was on the "
                      'tape. Recording, two more drive the head, with diodes to say how hard. The last three light HEARD when there is a carrier.'),
            'switch': ('Switch', "The head's 320 ohms pull down the wire of the key that is pressed, and a comparator sees it. SEND comes only when nothing "
                       'is heard. HOLD stops the reels until the station is on the air, or until somebody else is.'),
            'deck': ('Tape recorder', 'Its one head is a coil. The keys switch it between the two wires, and a motor behind a clutch turns the reels.')}.items()},
    },
    'voiceradio': {
        '': ('Voice radio',
             "Two stations that are never off the air. A voice goes from the red Voice board over SAY to the Red Sender, through the air on "
             "2.8 million swings a second, and from the Blue Receiver over DET to the blue loudspeaker. The other voice comes back the same "
             'way on 3.4 million, at the same time.'),
        **{f'{n}_{b}': c for n, own, other in (('red', '2.8', '3.4'), ('blue', '3.4', '2.8'), ('green', '5.2', '4.2')) for b, c in {
            'voice': ('Voice', 'The upper half of the op-amp makes the microphone 100 times louder. SAY rests at 5.5 volts and swings with the voice. '
                      'The lower half compares DET with REF: without a carrier its transistor shorts the hiss out. The amplifier drives the speaker.'),
            'sender': (f'{n.capitalize()} Sender', f'The quartz makes the JFET swing {own} million times a second, and a transistor drives the aerial with it. '
                       "Another in that one's supply follows SAY, so the carrier grows and shrinks with the voice."),
            'receiver': (f'{n.capitalize()} Receiver', f"Its quartz lets only {other} million swings a second through, the other station's. Two crystals take the voice off "
                         'them. If the carrier is too strong, it opens two JFETs that lead some of it away.')}.items()},
    },
    'radiobell': {
        '': ('Radio call bell',
             'Two circuits with nothing but air between them. The button makes the sender swing 620,000 times a second. Its aerial throws '
            "that wave out, and the receiver's aerial catches it."),
        'sender': ('Sender', "The quartz makes the JFET swing while the button's charge lasts. A transistor makes the swing larger, and the coil fits it to the aerial."),
        'receiver': ('Receiver', "Coil and capacitor pick one wave out. The crystal makes a small steady voltage of it, and four transistors make that large enough for the lamp and the bell."),
    },
}


def caption(m, name):
    """Title and text for a board of a machine."""
    return CAPTIONS[m.module][name]


def blocks(m, devices):
    """Title and text for blocks of a machine that are no boards: {name: (position, block, ...)}."""
    for name in devices:
        if name in CAPTIONS[m.module] and name not in m.boards:
            return CAPTIONS[m.module][name]
    kinds = {d[1] for d in devices.values()}
    lamps = sum('lamp' in d[1] or 'light' in d[1] for d in devices.values())
    names = ['supply'] * any('source' in k for k in kinds) + ['motor'] * ('dc_motor' in kinds) + ['tape recorder'] * ('tape_recorder' in kinds) \
        + ['aerial'] * ('aerial_insulator' in kinds) + ['lamps'] * (lamps > 1)
    return ' and '.join(names).capitalize(), CAPTIONS[m.module].get('blocks', 'Blocks that stand in the case beside the boards.')


# the factory's computer has the same cards
CAPTIONS['factory'].update({k: v for k, v in CAPTIONS['voltaic65'].items() if k in ('clock', 'high', 'low', 'data', 'processor', 'memory', 'program', 'keys')})
# the hall with a radio, and the hut that it talks to
CAPTIONS['radio65'] = CAPTIONS['voltaic65'] | {
    '': ('Voltaic-65 on the air',
         "All boards but two are on one bus, as in the plain Voltaic-65. The new one there is the Radio Card at $9000. SEND puts the "
         'Sender on the air, TALK moves its carrier up and down with the bits, and the Receiver brings the bits of others back as SOUND.'),
    'radio': ('Radio Card', 'A serial port as on the Tape card, for 450 bits a second. A flip-flop holds SEND at $9002. The other one sees HEARD go up, '
              'which is a carrier, and calls the processor away from its program with /IRQ.'),
    'sender': ('Radio Sender', "The quartz makes the JFET swing 2.25 million times a second while SEND is there, and a transistor drives the aerial with it. TALK works "
               "on that one's supply: while it is down all of the carrier goes out, while it is up a quarter."),
    'receiver': ('Radio Receiver', 'Coil and capacitor pick the carrier out, a JFET makes it larger, and two crystals take the bits off it. HEARD says that there is '
                 'one. HUSH turns it deaf while its own computer sends.'),
    'air': ('Radio supply', 'Twelve volts for the two boards that are not on the bus.'),
}
CAPTIONS['outpost'] = {k: v for k, v in CAPTIONS['radio65'].items() if k not in ('high', 'low', 'data', 'tape', 'deck', 'air', 'ps')} | {
    '': ('Outpost',
         'A small Voltaic-65 with a program of its own in the Program card, which it starts by itself. The bits of an order come in at the Receiver as '
         'SOUND and go to the Radio Card. The answer goes back over TALK and the Sender.'),
    'power': ('Power', 'Three regulators side by side make five volts of the twelve that also feed the radio.'),
}
# the machines with a repair order, as they are when they are sound
CAPTIONS |= {
    'job_lamps': {
        '': ('The street lamps',
             'All lamps hang side by side between the same two wires, so each gets the full 120 volts. A break before the first lamp takes all of '
             'them, a break after it only those beyond.'),
        'battery': ('Lamps', 'From the battery through fuse and switch to the lamps, and back.')},
    'job_pump': {
        '': ('The well pump',
             'Two circuits. The small one goes through the switch and the coil of the contactor. The big one goes through the contacts to the '
             'motor, whose field hangs across the same two wires as its armature.'),
        'battery': ('Motor and contactor', 'The coil closes the contacts, and they carry what the motor takes. The lamp is across the motor.')},
    'job_bell': {
        '': ('The alarm bell',
             'Three wires join the boards: 12 volts, GND, and RING, which is high for as long as the button is held.'),
        'call': ('Alarm bell call', 'The button joins RING to 12 volts. Let go, a resistor pulls it back to GND.'),
        'bell': ('Alarm bell', 'While RING is high the timer beats, and with each beat the transistor lets current through the buzzer.'),
        'pile': ('Thermopile', 'Over a fire it makes about 12 volts.')},
    'job_line': {
        '': ('The watch hut line',
             'Two wires go out and back over three poles. Measure between them, pole by pole: where the volts are gone, or fall by '
             'more than one or two, is the fault.'),
        'battery': ('Line and lamps', 'The near lamp, the far lamp and the voltmeter are all across the two wires.')},
    'job_mill': {
        '': ('The mill dynamo',
             'The dynamo feeds its own field. The relay hangs with its coil across the dynamo and joins it to the battery only once '
             'its volts are high enough. The lamp stays on the battery.'),
        'battery': ('Dynamo and battery', 'F+ goes to A+ and F- to A-. Swapped, the field works against what is left of the magnetism, and there are never any volts.')},
    'job_beacon': {
        '': ('The old beacon',
             'Two supplies with one GND: 120 volts for the lamp, 12 volts for the board. The lamp is always joined to +, and the board opens and '
             'closes its way back to -.'),
        'flasher': ('Beacon flasher', 'The timer goes up and down by itself, once in two seconds. While it is up, the IGBT lets the lamp have its current.'),
        'battery': ('Supplies and lamp', 'The battery with its fuse, the lamp on top, and the thermopile over the fire.')},
}
# each station of the voice radio, by itself
for _n, _other in (('red', 'blue'), ('blue', 'red'), ('green', 'red')):
    CAPTIONS[f'voiceradio_{_n}'] = {k: v for k, v in CAPTIONS['voiceradio'].items() if k.startswith(_n)} | {
        '': (f'Voice radio, {_n} station', f'The voice goes over SAY to the sender and its aerial. The voice of the {_other} station comes in at the other aerial, and from '
             'the receiver over DET to the loudspeaker. Both all the time.')}
CAPTIONS['voiceradio_green'][''] = (
    'Voice radio, green station', "It hears the red station by way of the relay, on 4.2 million swings a second, and answers on 5.2 million. The voice goes over SAY to "
    "the sender. The red station's comes from the receiver over DET to the loudspeaker.")
CAPTIONS['exchange'] = {
    '': ('Telephone exchange', 'Eight line selectors and three telephones. Each telephone has nothing but its two wires, and its current comes over them too. What joins two '
         'lines is inside the selectors, which stand side by side and pass everything on to each other. The five without a telephone are spare.'),
    'line11': ('Lines 11 to 18', 'A selector feeds its line, counts the pulses of the dial, and moves its wiper to the line with that number. One of them has the battery on it: '
               'they pass it on to each other.'),
}
CAPTIONS['network'] = {f'{desk} {k}': (f'{name}: {v[0]}', v[1]) for desk, name in (('grid', 'Grid desk'), ('store', 'Store'), ('works', 'Works desk'))
                       for k, v in {**CAPTIONS['voltaic65'], 'power': CAPTIONS['factory']['raw left']}.items()
                       if k in ('power', 'clock', 'processor', 'memory', 'program', 'screen', 'keys')} | {
    '': ('Computer Centre', 'Three computers, each on a bus of its own. All they share is the cable: two wires from one Network Port to the next. The slow dynamo gives '
         'them their twelve volts. The grid is the +120V: two dynamos feed it, and the machines hang on it, each behind a breaker and a switch.'),
    'grid net': ('Grid desk: Network Port', 'It puts up what the desk shares, and gives it to whoever asks. LINE A and LINE B are the cable.'),
    'store net': ('Store: Network Port', 'What comes over the cable goes to the drum, and what is on the drum over the cable.'),
    'works net': ('Works desk: Network Port', 'Once a second it fetches the 32 numbers of the grid desk.'),
    'grid meter': ('Grid desk: Meter Port', 'Display Links write on it: the volts, and the amperes of both dynamos.'),
    'works link': ('Works desk: Link Port', 'Channels 1 to 4 switch the lamps, the fan, the mill and the heater.'),
    'store drum': ('Store: Magnetic Drum', '512 sectors of 64 bytes at $9C00. The processor says which, and waits until it has come round to its head.'),
    'store screen': ('Store: Screen', 'It says what the store is asked for, and by whom.'),
    'dynamo1': ('Dynamos', 'Two on one grid, each behind its breaker. The third turns ten times slower, with its field on the grid: twelve volts for the computers.'),
    'lamps breaker': ('Lamps', 'The first on the works desk\'s list, and the last it gives up.'),
    'fan breaker': ('Fan', 'Its switch gives the motor its field at once. The armature comes in through the bank, whose ohms fall as the signal rises.'),
    'mill breaker': ('Mill', 'The same for the motor under the millstone.'),
    'heater breaker': ('Heater', 'Two kilowatts, more than all the others together. When there is too little it goes first.'),
    'kettle': ('Kettle', 'Two kilowatts more, with a switch by hand.'),
    'drum motor': ('Motor of the drum', 'It runs as long as the grid has volts. What is on the drum stays without it.'),
}
CAPTIONS['control_room'] = {
    '': ('Grid control room', 'Two dynamos and a battery feed three streets off one bus. Every machine and every breaker has an outstation on it, and all of those hang on the same '
         'pair of light wires, a and b, that ends at the cabinet. Orders and measurements both travel over that pair.'),
    'dynamo1': ('Dynamo 1', 'One outstation reads the dynamo and turns its knob. The other works its breaker, and measures the amps that go through it.'),
    'dynamo2': ('Dynamo 2', 'The same again. When it carries more than the first, the cabinet turns one knob down and the other up.'),
    'battery': ('Battery', 'It takes what the dynamos have to spare, and carries the bus when they stand still.'),
    'homes': ('Homes', 'The lamps in the room itself. They are given up last.'),
    'street': ('Street', 'The lamps on the roof. Second to go.'),
    'workshop': ('Workshop', 'Two heaters, by far the biggest load. When there is not enough for all, their breaker opens first.'),
    'cabinet': ('Control cabinet', 'It feeds the pair of wires and asks each outstation in turn. The mimic board above takes its picture from it without a wire.'),
}
CAPTIONS['nuclear'] = {
    '': ('Nuclear power station', 'Everything that keeps the reactor cool runs on one bus of 120 V: the pumps, the magnets that hold the rods, the gauges. The batteries carry it '
         'until there is steam, then the four dynamos do. The two alternators have nothing to do with it: what they make goes out.'),
    'battery 3': ('House bus', 'Three batteries side by side. The contactors let the dynamos feed them, and part when current wants to run back.'),
    'keeper': ('Rod keeper', 'Four comparators and a knob. The first three let it draw the rods only while the water is colder than the knob says, the heat is no more than '
               'water of that temperature can carry, and the reaction grows by less than two thirds of a power of ten a minute. The fourth lets them down.'),
    'draws out': ('Out and in', 'Two relays, worked by the keeper. They pull one end of the rods\' motors to + or to 0 V through a resistor, past the lever: gently.'),
    'motor a': ('Loop A', 'One motor turns both pumps of the loop. The resistor lets it start gently.'),
    'motor b': ('Loop B', 'The same again. Either loop alone carries off what the fuel still makes after the rods are in.'),
    'motor feed': ('Boiler feed', 'Two pumps on one motor, for six engines drink more than one pump gives.'),
    'motor fill': ('Filling the reactor', 'Before the start, and when it has lost water.'),
    'rods middle': ('Rods', 'SCRAM feeds the five magnets: open it, or lose the bus, and the rods fall in. The lever turns the five motors, forward or back, faster the further it is '
                    'pushed.'),
    'water gauge': ('Gauges', 'Each is a resistance across the bus with a contact that slides along it. So the voltmeter in the control room stands where the needle stands.'),
    'alternator 1': ('Line 1', '2400 V at 50 Hz, up to 40 kVA.'),
    'alternator 2': ('Line 2', 'The same, from the engines on the other side of the boiler.'),
    'lamp 0': ('Lamps', 'Of the control room, the hall, and over the reactor.'),
}
CAPTIONS['studio'] = {
    '': ('Television studio', 'The camera gives a volt for white and none for the pulses between the lines. The transmitter puts that on its carrier. The monitor in the '
         'wall hangs on the same pair of wires as the transmitter, and shows what goes out.'),
    'camera': ('Camera', '125 lines, 20 fields a second, and the sound of the stage on a carrier of its own over the picture.'),
    'sender': ('Transmitter', 'Channel 1: 45 million swings a second, the stronger the darker the picture, one watt in the pulses.'),
    'monitor': ('Monitor', 'A set like any other, switched to its picture socket.'),
    'aerial': ('Mast', 'The higher it stands, the further it reaches.'),
}
CAPTIONS['television'] = {
    '': ('Television at home', 'A set and its aerial. Everything else is in the set: the tuner, the two sweeps that move the beam, and the tube.'),
    'set': ('Set', 'On channel 1. It wants some 100 millionths of a volt from its aerial for a clear picture.'),
    'aerial': ('Aerial', 'It hears twice as well where it points.'),
}
CAPTIONS['phonebooth'] = {'': ('Phone booth', 'A telephone, and its two wires.'), 'phone': ('Telephone', 'Its two wires end on the roof.')}
# and what stands between stations that are too far apart
CAPTIONS['voicerelay'] = {
    '': ('Voice relay', "Two ways through one house. Above, what the red station says comes in on 2.8 million swings a second and goes out on 4.2 million, for the "
         'green one. Below, what the green one says comes in on 5.2 million and goes out on 3.4 million, which the red one listens to.'),
    **{f'{way}_{b}': c for way, who, own, to in (('out', 'red', '2.8', '4.2'), ('back', 'green', '5.2', '3.4')) for b, c in {
        'receiver': ('Receiver', f'Its quartz lets only {own} million swings a second through, the {who} station. Two crystals take the voice off them.'),
        'relay': ('Relay', 'The upper half of the op-amp makes the voice as large as the sender needs it, around half the supply. The lower half compares DET with REF: '
                  'without a carrier its transistor holds SAY down, and the sender sends nothing.'),
        'sender': ('Sender', f'The quartz makes the JFET swing {to} million times a second, and a transistor drives the aerial with it. SAY is the supply of that one, so the '
                   'carrier grows and shrinks with the voice.')}.items()},
}
CAPTIONS['relay65'] = {k: v for k, v in CAPTIONS['outpost'].items() if k not in ('inputs', 'outputs')} | {
    '': ('Relay for computers',
         'The outpost without its inputs and outputs, and with another program. The bits of a message come in at the Receiver as SOUND and go to the Radio Card. Once '
         'the air is free the same bits go out again over TALK and the Sender.'),
}
