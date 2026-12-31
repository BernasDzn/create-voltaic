"""Lays out, tries and builds machines.

    python3 tools/machines/make.py [name ...]     lay out what changed and write the schematics
"""
import importlib
import sys

from machine import Machine

MACHINES = ('voltaic16', 'crossing', 'quiz', 'vault', 'stopwatch', 'slots', 'alarm', 'weather', 'beats', 'supply', 'packing', 'link', 'departures', 'theatre', 'hoist',
            'lighthouse', 'organ', 'intercom', 'radiobell', 'recorder', 'taperadio', 'voiceradio', 'voiceradio_red', 'voiceradio_blue', 'voiceradio_green', 'voicerelay', 'exchange', 'phonebooth', 'studio', 'television',
            'voltaic65', 'radio65', 'outpost', 'relay65', 'factory', 'control_room', 'network', 'nuclear')
# what stands broken in the world: jobs.py builds these
JOBS = ('job_lamps', 'job_pump', 'job_bell', 'job_line', 'job_mill', 'job_beacon')


def load(name):
    m = Machine(name)
    if hasattr(m.source, 'machine'):    # (else it has no boards)
        m.source.machine(m)
    loose = m.unwired()
    if loose:
        print(f'{name}: not wired: {", ".join(loose)}')
    return m


if __name__ == '__main__':
    for n in sys.argv[1:] or MACHINES:
        m = load(n)
        m.source.schematic(m).write()
