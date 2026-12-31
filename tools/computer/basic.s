; BASIC for the Voltaic-65.
;
; A line is turned into the processor's own instructions as it is entered, so a program runs as fast as the machine can: a
; few thousand instructions a second. The line's text is kept beside them for LIST.
;
; All numbers are whole, -32768 to 32767. The names of numbers have up to eight letters, those of texts one letter and a $.

; ---- the machine -------------------------------------------------------------------------------------------------------

CH      = $8000         ; the character at the cursor; written, the cursor goes on
COL     = $8001         ; the cursor; read, bit 7 is up while the screen is busy
ROW     = $8002
INK     = $8003         ; written, the colours of what is written next; read, those of the character at the cursor
HOURS   = $8100         ; sixteenths of a second, the high byte
KEYT    = $8101         ; the last key, bit 7 up if it hadn't been taken, and takes it
BEAT    = $8102         ; sixteenths of a second, the low byte
HELD    = $8103         ; the keys held down; written, what wakes the processor: 1 a key, 2 a sixteenth of a second
WIRES   = $8200         ; eight wires out, eight in
SDATA   = $8300         ; the serial port (serial.v), with a tape recorder on it: a byte
SSET    = $8301         ; written, 1 listens, 2 sends; read, 7 one came, 6 one can go, 5 all went, 3 there is a signal

RDATA   = $9000         ; the radio card's serial port, whose bits a carrier has: as SDATA and SSET
RSET    = $9001
RCTL    = $9002         ; written, 1 sends; and the call that a carrier made on /IRQ is over
METERS  = $9800         ; the ports (port.v): 64 bytes of the page last written to the address PAGE on from there
LINKS   = $9900         ; what comes in on sixteen channels, what goes out
STOCKS  = $9A00         ; 1 counts, 2 orders, 3 names, and 0 once that is done; the number asked with and answered
PAGE    = $40
NET     = $9B00         ; the network port (net.v): 64 bytes of the page last written to NPAGE
NPAGE   = $9B40
NTO     = $9B80         ; written, whom to send to; read, 7 something came, 6 it sends, 5 the last one got there
NWHAT   = $9B81         ; written, what, and sends it; read, this one's number
NFREE   = $9B82         ; written, what came has been read
THERE   = $3F           ; a byte nobody uses, to see whether there is a port

; ---- memory ------------------------------------------------------------------------------------------------------------

T0      = $00           ; what a routine is handed besides A (low) and X (high)
T1      = $02
T2      = $04
T3      = $06
PTR     = $08
TI      = $0A           ; where in LINE the compiler reads
CP      = $0B           ; where it writes
ET      = $0D           ; what the expression just read is: see NUM and on
EV      = $0E
LT      = $10           ; the same of what stands left of an operator
LV      = $11
OP      = $13           ; the operator
WTI     = $14           ; the word at WTI: its token, where it ends, how long it is
WTOK    = $15
WEND    = $16
WL      = $17
BLK     = $18           ; the line being made
HTOP    = $1A           ; the end of the program
REFS    = $1C           ; the end of the table of jumps
LN      = $1E           ; a line's number
NVAR    = $20           ; names there are, A to Z among them
WEND2   = $21           ; where the operator just looked at ends
NFIX    = $22           ; IFs open in this line, times 2
REFB    = $23           ; REFS as this line began
RUNS    = $25           ; a program is running
COLS    = $26
ROWS    = $27
INKV    = $28           ; the colours in use
SEED    = $29
SBUF    = $2B           ; the last of the buffers for texts that was used
FSP     = $2C           ; loops under way
ATOP    = $2D           ; the start of the arrays, which grow down
DATAP   = $2F           ; the next of DATA, how many are left, and the line to look for more in
DATAN   = $31
DATAL   = $32
PREV    = $34           ; the line entered last
OUTS    = $36           ; the wires out
CPHASE  = $37           ; whether the cursor shows
CROW    = $38           ; the cursor's row as last looked at
WTOP    = $39           ; where in WRAPS the top row is
N0      = $3A           ; for multiplying, dividing and printing
N1      = $3C
N2      = $3E
N3      = $3F
NEG     = $40
PM      = $41           ; PLOT: the bit, the place
GX      = $42
GY      = $43
S0      = $44           ; texts: from here
S1      = $46           ; to there
HEADB   = $48           ; stands for the line before the first: next, number, code, jump
SROW    = $50           ; where what is typed starts: its row in WRAPS, its column, how many keys since
SCOL    = $51
TYPED   = $52
MOVED   = $53           ; the cursor was moved by hand
EROW    = $54
ECOL    = $55
WORD    = $57           ; nine bytes
IFCP    = $6A           ; where the IF being read began: written to, read from, IFs open
IFTI    = $6C
IFFIX   = $6D
IFNUM   = $6E           ; how many of its parts so far are numbers, not comparisons
FIXES   = $60           ; five addresses
RUNJ    = $72           ; a jump to the first line
TAPE    = $76           ; where the text from a tape is being read
SUM     = $78           ; its sums
RP      = $7A           ; the radio: a message, its sums, how much of it is to come, the last beat seen
RS1     = $7C
RS2     = $7D
RLEN    = $7E
RLIM    = $7F
RPAT    = $56           ; how many of the beats it waits for a message may be without a signal
RTO     = $6F           ; whom the message is for and what number it has
RSEQ    = $70
RTRY    = $71
RDEST   = $75           ; whom SEND is for
VARS    = $80           ; 64 numbers: A to Z, then those with names

LINE    = $0201         ; the line being read, its length before it
MOSTIN  = 158
WRAPS   = $02A0         ; for each of 64 rows, whether it goes on from the one above it
LASTS   = $02E0         ; for each last digit (of sixteen) of a station's number, the number of the last message from there
RCARD   = $02F0         ; whether there is a radio card
STATION = $02F1         ; the computer's number on the air, or 0
RCAME   = $02F2         ; it was called
RON     = $02F3         ; what RCTL was last given
RHEAD   = $02F4         ; which place of MAIL holds the oldest message, and which the next will take
RTAIL   = $02F5
RNEXT   = $02F6         ; the number of the message sent last
RWAIT   = $02F7
MAGIC   = $02F8
SENT    = $02FC         ; how many the last ORDER sent
MANY    = $02FE         ; and was to send
LIMS    = $0300         ; of each number's FOR: the end, the step, where the loop begins
STEPS   = $0380
BODIES  = $0400
ARRS    = $0480         ; arrays by letter: where, how many, how many across if they have two sizes
COUNTS  = $04B4
SIZES   = $04E8
LOOPS   = $0520         ; the loops under way
NAMES   = $0540         ; 38 names of eight letters
SNDP    = $0670         ; the text SEND has
RFROM   = $0672         ; whom the message that was read last is from
RSAID   = $0674         ; a relay: when it last said something
NCARD   = $0676         ; whether there is a network port
NSTORE  = $0677         ; the station that keeps programs and lines
NKIND   = $0678         ; what is sent, how many more tries, how it went
NTRY    = $0679
NHOW    = $067A
NPIECE  = $067B         ; which piece of a program, and where in it
NPOS    = $067C
NBYTE   = $067D
TOSTORE = $067E         ; bit 7 up: SAVE is to a store, not to a tape
STARTIT = $067F         ; a terminal: what is being loaded is to run
STRS    = $0680         ; A$ to Z$, 48 bytes each: length, letters
TEMPS   = $0C00         ; four texts being put together, 64 bytes each
REFTAB  = $0D00         ; jumps: where the address goes, the line it means
REFEND  = $1000
HEAP    = $1000         ; lines: next, number, code, jump at the end, DATA, text, 0, code
RAMEND  = $7E00
MAIL    = $7E00         ; eight places for messages, of 64 bytes: to, from, number, length, letters

L_NEXT  = 0
L_NUM   = 2
L_CODE  = 4
L_JUMP  = 6
L_DATA  = 8
L_TEXT  = 10

STRLEN  = 47
MOSTVAR = 38

; what an expression can be
NUM     = 0             ; in A and X as the code runs
CONST   = 1             ; EV
VAR     = 2             ; the zero page at EV
COND    = 3             ; in the flags: EV is the branch taken when it isn't so
PUSHED  = 4

; ---- start -------------------------------------------------------------------------------------------------------------

        .org $A000
squares: .squares 0             ; (each on a page of its own)
squareh: .squares 1
reset:  sei
        cld
        ldx #$FF
        txs
        stz RUNS
        stz HELD
        stz WIRES
        stz OUTS
        stz SSET
        stz CPHASE
        stz STATION
        jsr radio
        jsr cable
        stz LINKS+PAGE
        ldx #15
@o:     stz LINKS+16,x
        dex
        bpl @o
        stz COL                 ; (a screen that has just been switched on may miss the first)
        jsr settle
        stz COL
        jsr settle
        lda #$0A
        sta INKV
        sta INK
        jsr settle
        lda #12
        sta CH
        jsr settle
        ; how large is it? The cursor comes back to the left after the last column, and stays in the last row
        ldx #0
@c:     lda #32
        sta CH
        inx
        jsr settle
        lda COL
        bne @c
        stx COLS
@r:     lda ROW
        sta ROWS
        lda #13
        sta CH
        jsr settle
        lda ROW
        cmp ROWS
        bne @r
        inc ROWS
        jsr cls
        ldx #3
@m:     lda MAGIC,x
        cmp magic,x
        bne cold
        dex
        bpl @m
        bra warm
magic:  .byte "V65", 1
cold:   ldx #3
@m:     lda magic,x
        sta MAGIC,x
        dex
        bpl @m
        jsr new
warm:   jsr say
        .byte "VOLTAIC 65 BASIC", 13, 0
        jsr free
        jsr say
        .byte " BYTES FREE", 13, 0
        lda AUTO
.if STORE
        beq @first
        bmi ready
        jmp terminal
@first:
.endif
.if NOSTORE
        bne ready
.endif
        jsr say
        .byte "LOADING", 0
        ldx #<programs
        ldy #>programs
        jsr image
        jsr loadit
        jmp c_run

ready:  sei
        stz SSET
        jsr quit
        jsr fresh
        jsr say
        .byte "READY.", 13, 0
main:   ldx #$FF
        txs
        stz RUNS
        jsr edit
        jsr upper
        stz TI
        jsr peek
        beq main
        jsr isdig
        bcs direct
        jsr number              ; a line with a number is kept
        lda EV
        sta LN
        lda EV+1
        bmi @no
        sta LN+1
        jsr enter
        bra main
@no:    jmp syntax

; ---- commands and lines without a number -------------------------------------------------------------------------------

direct: ldx #$FF
        stx WTI
        jsr isalpha
        bcs @go
        jsr word
        cmp #C_FIRST
        bcc @go
        cmp #C_LAST+1
        bcs @go
        ldx WEND
        stx TI
        sec
        sbc #C_FIRST
        asl a
        tax
        jmp (commands,x)
@go:    lda #$FF                ; the rest is run at once, from the free memory
        sta LN
        sta LN+1
        jsr begin
        jsr compile
        lda #<ready
        ldx #>ready
        jsr emitjmp
        jsr resolve
        bcc @all
        lda N2
        sta LN
        lda N3
        sta LN+1
        jmp noline
@all:   lda REFB
        sta REFS
        lda REFB+1
        sta REFS+1
        lda #1
        ldy #L_CODE
start:  ldx #$FF                ; (a RETURN without a GOSUB)
        txs
        ldx #>(e_return-1)
        phx
        ldx #<(e_return-1)
        phx
        sta RUNS
        jsr settle
        jsr open
        lda (BLK),y
        sta PTR
        iny
        lda (BLK),y
        sta PTR+1
        jmp (PTR)

commands: .word c_run, c_list, c_new, c_load, c_save, c_help, c_free, c_files, c_kill

c_new:  jsr new
        jmp ready

new:    lda #<HEAP
        sta HTOP
        lda #>HEAP
        sta HTOP+1
        lda #<REFTAB
        sta REFS
        sta REFB
        lda #>REFTAB
        sta REFS+1
        sta REFB+1
        lda #26
        sta NVAR
        lda #<last
        sta HEADB+L_NEXT
        lda #>last
        sta HEADB+L_NEXT+1
        stz HEADB+L_NUM
        stz HEADB+L_NUM+1
        lda #RUNJ+1
        sta HEADB+L_JUMP
        stz HEADB+L_JUMP+1
        lda #HEADB
        sta PREV
        stz PREV+1
        lda #$4C
        sta RUNJ
        lda #<finish
        sta RUNJ+1
        lda #>finish
        sta RUNJ+2
        jmp clear

; stands after the last line
last:   .word 0, $FFFF, finish

c_run:  jsr clear
        lda #<REFTAB            ; does every jump lead somewhere?
        sta PTR
        lda #>REFTAB
        sta PTR+1
@l:     lda PTR
        cmp REFS
        bne @m
        lda PTR+1
        cmp REFS+1
        beq @go
@m:     ldy #1
        lda (PTR)
        sta T0
        lda (PTR),y
        sta T0+1
        lda (T0),y
        beq @none
        lda PTR
        clc
        adc #4
        sta PTR
        bcc @l
        inc PTR+1
        bra @l
@go:    lda #RUNJ+1
        sta BLK
        stz BLK+1
        ldy #0
        lda #$FF
        jmp start
@none:  ldy #2
        lda (PTR),y
        sta LN
        iny
        lda (PTR),y
        sta LN+1
noline: jsr say
        .byte "THERE IS NO LINE ", 0
        lda LN
        ldx LN+1
        jsr prnum
        jsr newline
        lda REFB
        sta REFS
        lda REFB+1
        sta REFS+1
        jmp ready

finish: jmp ready

; forgets all values
clear:  ldx #31
@v:     stz VARS,x
        stz VARS+32,x
        stz VARS+64,x
        stz VARS+96,x
        dex
        bpl @v
        ldx #51
@a:     stz ARRS,x
        stz COUNTS,x
        stz SIZES,x
        dex
        bpl @a
        ldx #25
@s:     lda strlocs,x
        sta PTR
        lda strlocs+26,x
        sta PTR+1
        lda #0
        sta (PTR)
        dex
        bpl @s
        stz FSP
        lda #<RAMEND
        sta ATOP
        lda #>RAMEND
        sta ATOP+1
restore: lda HEADB
        sta DATAL
        lda HEADB+1
        sta DATAL+1
        stz DATAN
        rts

c_free: jsr free
        jsr say
        .byte " BYTES", 13, 0
        jmp ready
free:   sec
        lda ATOP
        sbc HTOP
        pha
        lda ATOP+1
        sbc HTOP+1
        tax
        pla
        jmp prnum

; LIST, LIST 100, LIST 100-200
c_list: inc RUNS                ; (so that it can be stopped)
        stz T2
        stz T2+1
        lda #$FE
        sta T3+1
        sta T3
        jsr peek
        beq @go
        jsr isdig
        bcs @to
        jsr number
        lda EV
        sta T2
        sta T3
        lda EV+1
        sta T2+1
        sta T3+1
@to:    jsr peek
        cmp #'-'
        bne @go
        inc TI
        lda #$FE
        sta T3+1
        jsr peek
        beq @go
        jsr isdig
        bcs @go
        jsr number
        lda EV
        sta T3
        lda EV+1
        sta T3+1
@go:    lda HEADB
        sta PTR
        lda HEADB+1
        sta PTR+1
@line:  ldy #L_NUM
        lda (PTR),y
        cmp T2
        iny
        lda (PTR),y
        sbc T2+1
        bcc @next
        lda T3
        ldy #L_NUM
        cmp (PTR),y
        iny
        lda T3+1
        sbc (PTR),y
        bcc @end
        dey
        lda (PTR),y
        pha
        iny
        lda (PTR),y
        tax
        pla
        jsr prnum
        lda #32
        jsr putw
        ldy #L_TEXT
@t:     lda (PTR),y
        beq @eol
        jsr putw
        iny
        bne @t
@eol:   jsr newline
@next:  ldy #1
        lda (PTR)
        tax
        lda (PTR),y
        stx PTR
        sta PTR+1
        bra @line
@end:   jmp ready

; ---- a line with a number ----------------------------------------------------------------------------------------------

enter:  jsr peek
        bne @new
        jsr remove              ; nothing after the number: the line goes
        lda T1
        sta PREV
        lda T1+1
        sta PREV+1
        lda #0
        tax
        jmp aim
@new:   jsr begin
        jsr compile
        ; it ends in a jump to the line after it
        lda CP
        clc
        adc #1
        ldy #L_JUMP
        sta (BLK),y
        iny
        lda CP+1
        adc #0
        sta (BLK),y
        jsr emitjmp
        lda CP
        sta HTOP
        lda CP+1
        sta HTOP+1
        jsr resolve
        jsr remove
        ; T1 is the line before the place for it, T2 the one after
        ldy #1
        lda BLK
        sta (T1)
        sta PREV
        lda BLK+1
        sta (T1),y
        sta PREV+1
        lda T2
        sta (BLK)
        lda T2+1
        sta (BLK),y
        lda BLK
        ldx BLK+1
        jsr joins
        lda BLK
        sta T1
        lda BLK+1
        sta T1+1
        lda T2
        ldx T2+1
        jsr joins
        ldy #L_CODE+1
        lda (BLK),y
        tax
        dey
        lda (BLK),y
; all jumps to line LN go to A X
aim:    sta T0
        stx T0+1
        lda #<REFTAB
        sta PTR
        lda #>REFTAB
        sta PTR+1
@l:     lda PTR
        cmp REFS
        bne @m
        lda PTR+1
        cmp REFS+1
        beq @end
@m:     ldy #2
        lda (PTR),y
        cmp LN
        bne @on
        iny
        lda (PTR),y
        cmp LN+1
        bne @on
        lda T0
        ldx T0+1
        jsr aims
@on:    lda PTR
        clc
        adc #4
        sta PTR
        bcc @l
        inc PTR+1
        bra @l
@end:   lda REFS
        sta REFB
        lda REFS+1
        sta REFB+1
        rts
; the jump at PTR in the table goes to A X
aims:   pha
        ldy #1
        lda (PTR)
        sta T1
        lda (PTR),y
        sta T1+1
        pla
        sta (T1)
        txa
        sta (T1),y
        rts

; the jump at the end of line T1 goes to the code of line A X
joins:  sta T0
        stx T0+1
        ldy #L_JUMP
        lda (T1),y
        sta PTR
        iny
        lda (T1),y
        sta PTR+1
        ldy #L_CODE
        lda (T0),y
        sta (PTR)
        iny
        lda (T0),y
        ldy #1
        sta (PTR),y
        rts

; takes line LN out if there is one; T1 is then the line before it, T2 the one after
remove: lda PREV
        sta T1
        lda PREV+1
        sta T1+1
        ldy #L_NUM
        lda (T1),y
        cmp LN
        iny
        lda (T1),y
        sbc LN+1
        bcc @look
        lda #HEADB
        sta T1
        stz T1+1
@look:  ldy #1
        lda (T1)
        sta T2
        lda (T1),y
        sta T2+1
        ldy #L_NUM
        lda (T2),y
        cmp LN
        iny
        lda (T2),y
        sbc LN+1
        bcs @here
        lda T2
        sta T1
        lda T2+1
        sta T1+1
        bra @look
@here:  lda (T2),y
        cmp LN+1
        bne @done
        dey
        lda (T2),y
        cmp LN
        bne @done
        ; its jumps go: those between its start and its end
        ldy #L_JUMP
        lda (T2),y
        sta T3
        iny
        lda (T2),y
        sta T3+1
        jsr unref
        lda (T2)
        sta (T1)
        pha
        ldy #1
        lda (T2),y
        sta (T1),y
        sta T2+1
        pla
        sta T2
        ldx T2+1
        jmp joins
@done:  rts

; takes the jumps from T2 to T3 out of the table
unref:  lda #<REFTAB
        sta PTR
        sta N0
        lda #>REFTAB
        sta PTR+1
        sta N0+1
@l:     lda PTR
        cmp REFS
        bne @m
        lda PTR+1
        cmp REFS+1
        beq @end
@m:     ldy #1
        lda (PTR)
        cmp T2
        lda (PTR),y
        sbc T2+1
        bcc @keep
        lda T3
        cmp (PTR)
        lda T3+1
        sbc (PTR),y
        bcs @drop
@keep:  ldy #3
@c:     lda (PTR),y
        sta (N0),y
        dey
        bpl @c
        lda N0
        clc
        adc #4
        sta N0
        bcc @drop
        inc N0+1
@drop:  lda PTR
        clc
        adc #4
        sta PTR
        bcc @l
        inc PTR+1
        bra @l
@end:   lda N0
        sta REFS
        lda N0+1
        sta REFS+1
        rts

; gives the jumps that this line has their addresses, 0 if there is no such line: then C is set and LN the last such
resolve: stz T3
        lda REFB
        sta PTR
        lda REFB+1
        sta PTR+1
@l:     lda PTR
        cmp REFS
        bne @m
        lda PTR+1
        cmp REFS+1
        bne @m
        lsr T3
        rts
@m:     lda HEADB
        ldx HEADB+1
@f:     sta T2
        stx T2+1
        ldy #L_NUM
        lda (T2),y
        cmp (PTR),y
        iny
        lda (T2),y
        sbc (PTR),y
        bcs @is
        ldy #1
        lda (T2),y
        tax
        lda (T2)
        bra @f
@is:    lda (T2),y
        cmp (PTR),y
        bne @none
        dey
        lda (T2),y
        cmp (PTR),y
        bne @none
        ldy #L_CODE+1
        lda (T2),y
        tax
        dey
        lda (T2),y
        bra @set
@none:  bit LN+1                ; (only a line that is to run at once is told)
        bpl @not
        ldy #2
        lda (PTR),y
        sta N2
        iny
        lda (PTR),y
        sta N3
        inc T3
@not:   lda #0
        tax
@set:   jsr aims
        lda PTR
        clc
        adc #4
        sta PTR
        bcc @l
        inc PTR+1
        bra @l

; ---- the compiler ------------------------------------------------------------------------------------------------------

; starts line LN at the end of the program, with the text from TI on
begin:  lda REFS
        sta REFB
        lda REFS+1
        sta REFB+1
        lda HTOP
        sta BLK
        lda HTOP+1
        sta BLK+1
        clc
        adc #3                  ; no line makes more than 700 bytes
        cmp ATOP+1
        bcc @room
        jmp e_mem
@room:  lda #0
        ldy #L_DATA+1
        sta (BLK),y
        dey
        sta (BLK),y
        ldy #L_NUM
        lda LN
        sta (BLK),y
        iny
        lda LN+1
        sta (BLK),y
        ldy #L_TEXT
        ldx TI
@t:     lda LINE,x
        sta (BLK),y
        beq @z
        inx
        iny
        bne @t
@z:     tya
        sec
        adc BLK
        sta CP
        lda BLK+1
        adc #0
        sta CP+1
        ldy #L_CODE
        lda CP
        sta (BLK),y
        iny
        lda CP+1
        sta (BLK),y
        stz NFIX
        lda #$FF
        sta WTI
        rts

emit:   sta (CP)
        inc CP
        bne @r
        inc CP+1
@r:     rts

emitjmp: pha
        lda #$4C
        bra emita
emitjsr: pha                    ; JSR to A X
        lda #$20
emita:  jsr emit
        pla
        jsr emit
        txa
        bra emit

.macro call to
        lda #<\to
        ldx #>\to
        jsr emitjsr
.endm

; writes the template at Y
.macro tpl which
        ldy #\which-T_PUSH
        jsr template
.endm
template: ldx T_PUSH,y
@l:     iny
        lda T_PUSH,y
        sta (CP)
        inc CP
        bne @n
        inc CP+1
@n:     dex
        bne @l
        rts
T_PUSH: .byte 2, $48, $DA                               ; pha phx
T_PULL: .byte 6, $85, T0, $86, T0+1, $FA, $68           ; sta T0 stx T0+1 plx pla
T_PLA:  .byte 2, $FA, $68                               ; plx pla
T_T0:   .byte 4, $85, T0, $86, T0+1
T_T1:   .byte 4, $85, T1, $86, T1+1
T_HI:   .byte 2, $A8, $8A                               ; tay txa
T_TX:   .byte 2, $AA, $98                               ; tax tya
T_DEEP: .byte 8, $BA, $E0, 16, $B0, 3, $20, <e_deep, >e_deep   ; tsx cpx #16 bcs +3 jsr
T_KEEP: .byte 6, $A5, PTR+1, $48, $A5, PTR, $48         ; lda PTR+1 pha lda PTR pha
T_BACK: .byte 10, $85, T0, $86, T0+1, $68, $85, PTR, $68, $85, PTR+1
T_LESS: .byte 4, $50, 2, $49, $80                       ; bvc +2 eor #$80
T_TEST: .byte 4, $86, T0, $05, T0                       ; stx T0 ora T0
T_TRUE: .byte 6, $A9, $FF, $2C, $A9, 0, $AA             ; lda #$FF bit.. lda #0 tax
T_ZX:   .byte 2, $A2, 0                                 ; ldx #0
T_PEEK: .byte 4, $B2, T0, $A2, 0                        ; lda (T0) ldx #0

; the next character that isn't a space, without taking it
peek:   ldx TI
@s:     lda LINE,x
        cmp #32
        bne @d
        inx
        bra @s
@d:     stx TI
        ora #0
        rts

; takes the character A, or it is an error
expect: sta T0
        jsr peek
        cmp T0
        bne syntax
        inc TI
        rts

isdig:  cmp #'0'                ; C clear for 0 to 9
        bcc @no
        cmp #'9'+1
        rts
@no:    sec
        rts
isalpha: cmp #'A'
        bcc @no
        cmp #'Z'+1
        rts
@no:    sec
        rts

syntax: lda REFB
        sta REFS
        lda REFB+1
        sta REFS+1
        lda TI
        pha
        ; the line again up to where it stops making sense
        ldx #0
@l:     cpx TI
        beq @m
        lda LINE,x
        beq @m
        jsr putw
        inx
        bne @l
@m:     pla
        jsr say
        .byte " <- WHAT?", 13, 0
        jmp ready

; the statements up to the end of the line
compile: jsr stat
        jsr peek
        beq @end
        cmp #':'
        bne @else
        inc TI
        bra compile
@else:  jsr isalpha
        bcs syntax
        jsr word
        cmp #K_ELSE
        bne syntax
        lda WEND
        sta TI
        ; what was so ends here: over the rest of the line, which begins what wasn't
        ldx NFIX
        beq syntax
        jsr emitjmp
@pop:   jsr unfix
        bmi @pop
        jsr fixup
        jsr linenum
        bra compile
@end:   ldx NFIX
        beq @r
        jsr unfix
        bra @end
@r:     rts

; the last jump of the pile leads here; N is set if the one before it is of the same IF
unfix:  ldx NFIX
        dex
        dex
        stx NFIX
        lda FIXES,x
        sta T0
        lda FIXES+1,x
        pha
        and #$7F
        sta T0+1
        jsr patch
        pla
        rts

; the address of the jump just written goes on the pile of those that lead to a place still to come
fixup:  ldx NFIX
        cpx #10
        beq syntax
        sec
        lda CP
        sbc #2
        sta FIXES,x
        lda CP+1
        sbc #0
        sta FIXES+1,x
        inx
        inx
        stx NFIX
        rts
; the jump whose address is at T0 leads here
patch:  ldy #1
        lda CP
        sta (T0)
        lda CP+1
        sta (T0),y
        rts

; one statement
stat:   jsr peek
        beq @r
        cmp #':'
        beq @r
        cmp #'?'
        beq @print
        cmp #'\''
        beq s_rem
        jsr isalpha
        bcs syntax2
        jsr word
        beq @let
        cmp #F_LINK
        beq s_link
        cmp #S_LAST+1
        bcs @let
        ldx WEND
        stx TI
        asl a
        tax
        jmp (statements-2,x)
@let:   jmp let
@print: inc TI
        jmp s_print
@r:     rts
syntax2: jmp syntax

s_link: ldx WEND                ; LINK channel, strength
        stx TI
        jsr two
        call linkout
        rts

s_rem:
s_data0: ldx TI
@l:     lda LINE,x
        beq @e
        inx
        bra @l
@e:     stx TI
        rts

; a line number where a statement could stand: GOTO it
linenum: jsr peek
        jsr isdig
        bcs @r
        jmp s_goto
@r:     rts

; the word at TI: A is its token, 0 for none; WORD, WL and WEND say what it is
word:   ldx TI
        cpx WTI
        bne @new
        lda WTOK
        rts
@new:   stx WTI
        stz WTOK
        ldy #0
@g:     lda LINE,x              ; letters first: they may be a word of the language
        cmp #'$'
        beq @text
        jsr isalpha
        bcs @end
        cpy #8
        bcs @n
        sta WORD,y
        iny
@n:     inx
        bra @g
@text:  sta WORD,y
        iny
        inx
@end:   stx WEND
        sty WL
        lda #0
        sta WORD,y
        cpy #2
        bcc @more
        lda WORD
        sec
        sbc #'A'
        asl a
        tax
        lda keywords,x
        sta PTR
        lda keywords+1,x
        sta PTR+1
        ldy #0
@e:     ldx #1
@c:     lda (PTR),y
        bmi @all
        beq @more
        cmp WORD,x
        bne @skip
        inx
        iny
        bra @c
@all:   cpx WL
        beq @is
        iny
        bra @e
@skip:  iny
        lda (PTR),y
        bpl @skip
        iny
        bra @e
@is:    and #$7F
        sta WTOK
        rts
@more:  ldx WEND                ; no, a name: digits belong to it too
        ldy WL
        lda WORD-1,y
        cmp #'$'
        beq @var
@h:     lda LINE,x
        jsr isdig
        bcc @in
        jsr isalpha
        bcs @z
@in:    cpy #8
        bcs @o
        sta WORD,y
        iny
@o:     inx
        bra @h
@z:     stx WEND
        sty WL
        lda #0
@w:     sta WORD,y
        iny
        cpy #9
        bcc @w
@var:   lda #0
        rts

; a number of the source, decimal or after a $ sixteens, into EV
number: stz EV
        stz EV+1
        ldx TI
        lda LINE,x
        cmp #'$'
        beq @hex
@l:     lda LINE,x
        jsr isdig
        bcs @r
        and #15
        pha
        lda EV                  ; times ten
        ldy EV+1
        asl a
        rol EV+1
        asl a
        rol EV+1
        clc
        adc EV
        sta EV
        tya
        adc EV+1
        asl EV
        rol a
        sta EV+1
        pla
        clc
        adc EV
        sta EV
        bcc @n
        inc EV+1
@n:     inx
        bra @l
@hex:   inx
        lda LINE,x
        jsr isdig
        bcc @d
        cmp #'A'
        bcc @r
        cmp #'G'
        bcs @r
        sbc #6
@d:     and #15
        ldy #4
@s:     asl EV
        rol EV+1
        dey
        bne @s
        tsb EV
        bra @hex
@r:     stx TI
        lda #CONST
        sta ET
        rts

; the number called WORD, taken from the source: X is twice its place among VARS. C set if it is a text
varref: ldx WEND
        stx TI
        ldx WL
        lda WORD-1,x
        cmp #'$'
        beq @text
        lda WORD
        cpx #1
        bne @name
        sec
        sbc #'A'
@x:     asl a
        tax
        clc
        rts
@text:  cpx #2
        bne syntax3
        lda WORD
        sec
        sbc #'A'
        tax
        sec
        rts
@name:  lda #<NAMES
        sta PTR
        lda #>NAMES
        sta PTR+1
        ldx #26
@l:     cpx NVAR
        bcs @none
        ldy #7
@c:     lda (PTR),y
        cmp WORD,y
        bne @next
        dey
        bpl @c
        txa
        bra @x
@next:  lda PTR
        clc
        adc #8
        sta PTR
        bcc @i
        inc PTR+1
@i:     inx
        bra @l
@none:  cpx #26+MOSTVAR
        bcs @many
        ldy #7
@s:     lda WORD,y
        sta (PTR),y
        dey
        bpl @s
        inx
        stx NVAR
        dex
        txa
        bra @x
@many:  jmp e_names
syntax3: jmp syntax

; ---- expressions -------------------------------------------------------------------------------------------------------

; Read an expression; ET and EV say what it is.
expr:   lda #1
; one with operators that bind at least as tightly as A
exprp:  pha
        jsr primary
        bra eloop
; the same, its first part having been read
exprm:  pha
eloop:  jsr oper
        ; A is how tightly the operator that comes binds, 0 if none does; Y is the operator
        tsx
        cmp $0101,x
        bcs @go
        pla
        rts
@go:    sty OP
        ldx WEND2
        stx TI
        pha                     ; how tightly
        lda ET
        cmp #COND
        bne @l
        jsr toax
@l:     lda OP
        pha
        lda EV+1
        pha
        lda EV
        pha
        lda ET
        pha
        jsr simple
        bcs @hard
        jsr oper                ; a plain number: does what follows bind it more tightly?
        tsx
        cmp $0105,x
        beq @both
        bcc @both
        jsr keep
        tsx
        lda $0105,x
        inc a
        jsr exprm
        bra @both
@hard:  jsr keep
        tsx
        lda $0105,x
        inc a
        jsr exprp
@both:  pla
        sta LT
        pla
        sta LV
        pla
        sta LV+1
        pla
        sta OP
        pla
        jsr combine
        bra eloop

; the left side is in A and X as the right one is worked out: it goes on the stack
keep:   tsx
        lda $0103,x
        bne @r
        lda #PUSHED
        sta $0103,x
        tpl T_PUSH
@r:     rts

; the operator at TI: A how tightly it binds, Y which
oper:   jsr peek
        inx
        stx WEND2
        ldy #O_ADD
        cmp #'+'
        beq @5
        iny
        cmp #'-'
        beq @5
        iny
        cmp #'*'
        beq @6
        iny
        cmp #'/'
        beq @6
        cmp #'='
        beq @eq
        cmp #'<'
        beq @lt
        cmp #'>'
        beq @gt
        jsr isalpha
        bcs @no
        jsr word
        ldx WEND
        stx WEND2
        ldy #O_MOD
        cmp #K_MOD
        beq @6
        ldy #O_AND
        cmp #K_AND
        beq @2
        iny
        cmp #K_OR
        beq @1
        iny
        cmp #K_XOR
        beq @1
@no:    lda #0
        rts
@1:     lda #1
        rts
@2:     lda #2
        rts
@eq:    ldy #O_EQ
@4:     lda #4
        rts
@5:     lda #5
        rts
@6:     lda #6
        rts
@lt:    lda LINE,x
        ldy #O_LE
        cmp #'='
        beq @two
        ldy #O_NE
        cmp #'>'
        beq @two
        ldy #O_LT
        bra @4
@gt:    lda LINE,x
        ldy #O_GE
        cmp #'='
        beq @two
        ldy #O_GT
        bra @4
@two:   inc WEND2
        bra @4

O_ADD   = 0
O_SUB   = 1
O_MUL   = 2
O_DIV   = 3
O_MOD   = 4
O_AND   = 5
O_OR    = 6
O_XOR   = 7
O_EQ    = 8
O_NE    = 9
O_LT    = 10
O_GE    = 11
O_GT    = 12
O_LE    = 13

; a plain number or name at TI, C clear if that is what it was. Nothing is written for it
simple: jsr peek
        jsr isdig
        bcc @num
        cmp #'$'
        beq @num
        jsr isalpha
        bcs @no
        jsr word
        bne @no
        ldx WL
        lda WORD-1,x
        cmp #'$'
        beq @no
        ldx WEND                ; an array?
@s:     lda LINE,x
        inx
        cmp #32
        beq @s
        cmp #'('
        beq @no
        jsr varref
        txa
        clc
        adc #VARS
        sta EV
        lda #VAR
        sta ET
        clc
        rts
@num:   jsr number
        clc
        rts
@no:    sec
        rts

primary: jsr simple
        bcc @r
        ldx TI
        lda LINE,x
        cmp #'('
        beq @paren
        cmp #'-'
        beq @minus
        cmp #'"'
        beq @text
        jsr isalpha
        bcs syntax4
        lda WTOK
        beq @array
        cmp #F_FIRST
        bcc syntax4
        cmp #F_TEXT
        bcs @text
        ldx WEND
        stx TI
        sec
        sbc #F_FIRST
        asl a
        tax
        jmp (functions,x)
@r:     rts
@paren: inc TI
        jsr expr
        lda ET
        cmp #COND
        bne @p
        jsr toax
@p:     lda #')'
        jmp expect
@minus: inc TI
        lda #7
        jsr exprp
        lda ET
        cmp #CONST
        bne @neg
        sec
        lda #0
        sbc EV
        sta EV
        lda #0
        sbc EV+1
        sta EV+1
        rts
@neg:   jsr toax
        call negate
        rts
@array: ldx WL
        lda WORD-1,x
        cmp #'$'
        beq @text
        jsr element
        call fetch
        bra isnum
@text:  jsr strexpr             ; texts are only numbers when they are compared
        tpl T_PUSH
        jsr oper
        cmp #4
        bne syntax4
        phy
        ldx WEND2
        stx TI
        jsr strexpr
        tpl T_PULL
        call strcmp
        pla
        sta OP
        stz LT
        lda #CONST
        sta ET
        stz EV
        stz EV+1
        jmp combine
syntax4: jmp syntax

isnum:  stz ET
        rts

; an element of an array, the name of which is WORD: code that leaves its address in PTR
element: jsr varref
        cpx #52
        bcs syntax4
        phx
        lda #'('
        jsr expect
        jsr exprax
        jsr peek
        cmp #','
        bne @one
        inc TI
        jsr twomore
        jsr @end
        call place2
        rts
@one:   jsr @end
        call place1
        rts
@end:   lda #')'
        jsr expect
        plx
        ply
        pla                     ; the array's number
        phy
        phx
        pha
        lda #$A0                ; ldy #
        jsr emit
        pla
        jmp emit

; an expression, worked out into A and X
exprax: jsr expr
toax:   lda ET
        beq @r
        cmp #COND
        beq @cond
        lda #$A9
        jsr alu
        lda #$A2
        jsr idx
        stz ET
@r:     rts
@cond:  lda EV                  ; branch if not so: over the $FF and the BIT that hides the 0
        jsr emit
        lda #3
        jsr emit
        tpl T_TRUE
        stz ET
        rts

; writes an instruction of the group of LDA (its code for an immediate number in A) with the low byte of ET, EV
alu:    ldx ET
        cpx #CONST
        beq @imm
        sec
        sbc #4
        jsr emit
        lda EV
        jmp emit
@imm:   jsr emit
        lda EV
        jmp emit
; with the high one
aluh:   ldx ET
        cpx #CONST
        beq @imm
        sec
        sbc #4
        jsr emit
        lda EV
        inc a
        jmp emit
@imm:   jsr emit
        lda EV+1
        jmp emit
; one of the group of LDX with the high one
idx:    ldx ET
        cpx #CONST
        beq @imm
        clc
        adc #4
        jsr emit
        lda EV
        inc a
        jmp emit
@imm:   jsr emit
        lda EV+1
        jmp emit

; the condition is so if the flags say it is: makes ET, EV one
tocond: lda ET
        cmp #COND
        beq @r
        jsr toax
        tpl T_TEST
        lda #COND
        sta ET
        lda #$F0
        sta EV
@r:     rts

; LT, LV and ET, EV with OP between them
combine: lda ET
        cmp #COND
        bne @c
        jsr toax
@c:     lda ET
        beq @right
        lda LT                  ; the right side needs no working out
        beq @gen
        cmp #PUSHED
        beq @back
        jsr swap
        jsr toax
        jsr swap
        bra @gen
@back:  tpl T_PLA
        bra @gen
@right: lda LT                  ; it is in A and X
        cmp #PUSHED
        beq @pull
        ldx OP
        lda commutes,x
        beq @turn
        jsr swap                ; the other way about is as good
        bra @gen
@turn:  tpl T_T0
        jsr swap
        jsr toax
        bra @t0
@pull:  tpl T_PULL
@t0:    lda #VAR
        sta ET
        lda #T0
        sta EV
; the left side is in A and X, the right one is ET, EV
@gen:   ldx OP
        lda opgen,x
        tax
        jmp (gens,x)

swap:   ldx ET
        lda LT
        sta ET
        stx LT
        ldx EV
        lda LV
        sta EV
        stx LV
        ldx EV+1
        lda LV+1
        sta EV+1
        stx LV+1
        rts

commutes: .byte 1, 0, 1, 0, 0, 1, 1, 1, 1, 1, 0, 0, 0, 0
opgen:  .byte 0, 2, 4, 6, 8, 10, 12, 14, 16, 18, 20, 22, 24, 26
gens:   .word g_add, g_sub, g_mul, g_div, g_mod, g_and, g_or, g_xor, g_eq, g_ne, g_lt, g_ge, g_gt, g_le

g_add:  lda #$18
        jsr emit
        lda #$69
        jsr small
        bcs @long
        ldx #$90                ; bcc +1 inx
        lda #$E8
        bra carry
@long:  lda #$69
        jmp wide
g_sub:  lda #$38
        jsr emit
        lda #$E9
        jsr small
        bcs g_l
        ldx #$B0                ; bcs +1 dex
        lda #$CA
carry:  pha
        txa
        jsr emit
        lda #1
        jsr emit
        pla
        jsr emit
        jmp isnum
g_l:  lda #$E9
        jmp wide
; writes operation A with a constant below 256 and clears C, or sets it
small:  pha
        lda ET
        cmp #CONST
        bne @no
        lda EV+1
        bne @no
        pla
        jsr alu
        clc
        rts
@no:    pla
        sec
        rts
; operation A on both bytes
wide:   pha
        jsr alu
        tpl T_HI
        pla
        jsr aluh
        tpl T_TX
        jmp isnum
g_and:  lda #$29
        bra wide
g_or:   lda #$09
        bra wide
g_xor:  lda #$49
        bra wide

; the right side goes to T0 if it isn't there, for a routine
tot0:   lda ET
        cmp #VAR
        bne @load
        lda EV
        cmp #T0
        beq @r
@load:  lda #$A0                ; ldy, sty
        ldx ET
        cpx #CONST
        beq @imm
        lda #$A4
        jsr emit
        lda EV
        jsr emit
        jsr @sty
        lda #$A4
        jsr emit
        lda EV
        inc a
        bra @hi
@imm:   jsr emit
        lda EV
        jsr emit
        jsr @sty
        lda #$A0
        jsr emit
        lda EV+1
@hi:    jsr emit
        lda #$84
        jsr emit
        lda #T0+1
        jmp emit
@sty:   lda #$84
        jsr emit
        lda #T0
        jmp emit
@r:     rts

g_mul:  jsr tot0
        call multiply
        jmp isnum
g_div:  jsr tot0
        call divide
        jmp isnum
g_mod:  jsr tot0
        call modulo
        jmp isnum

g_eq:   lda #$D0
        bra g_e
g_ne:   lda #$F0
g_e:     pha
        lda #$C9
        jsr alu
        lda #$D0                ; the low bytes differ: that settles it
        jsr emit
        lda #2
        jsr emit
        lda #$E0
        jsr idx
        pla
iscond: sta EV
        lda #COND
        sta ET
        rts
g_ge:   lda #$30
        bra less
g_lt:   lda #$10
less:   pha
        lda #$C9
        jsr alu
        lda #$8A
        jsr emit
        lda #$E9
        jsr aluh
        tpl T_LESS
        pla
        bra iscond
g_gt:   lda #$30                ; more than n: at least n + 1
        ldx #$10
        bra g_g
g_le:   lda #$10
        ldx #$30
g_g:     ldy ET
        cpy #CONST
        bne @swap
        inc EV
        bne less
        inc EV+1
        ldy EV+1
        cpy #$80
        bne less
        dec EV+1                ; (there is no number after 32767)
        dec EV
@swap:  phx                     ; more than a variable: that is less than this
        tpl T_T1
        jsr toax
        lda #VAR
        sta ET
        lda #T1
        sta EV
        pla
        bra less

; ---- functions ---------------------------------------------------------------------------------------------------------

functions: .word f_abs, f_sgn, f_rnd, f_peek, f_key, f_held, f_time, f_in, f_char, f_not, f_len, f_asc, f_val, f_sqr
        .word f_sin, f_cos, f_width, f_height, f_meter, f_link, f_stock, f_sent, f_from, f_shared

.macro onearg routine
        jsr arg
        call \routine
        jmp isnum
.endm
; one argument in brackets
arg:    lda #'('
        jsr expect
        jsr exprax
close:  lda #')'
        jmp expect
f_abs:  onearg absolute
f_sgn:  onearg sign
f_rnd:  onearg random
f_sqr:  onearg root
f_in:   onearg wirein
f_sin:  onearg sine
f_cos:  onearg cosine
f_meter: onearg meter
f_link: onearg linkin
f_shared: onearg shared
f_width: lda #COLS
        bra f_size
f_height: lda #ROWS
f_size: pha
        lda #$A5
        jsr emit
        pla
        jsr emit
        tpl T_ZX
        jmp isnum
f_not:  lda #4
        jsr exprp
        jsr toax
        call invert
        jmp isnum
f_key:  call getkey
        jmp isnum
f_time: call time
        jmp isnum
f_held: lda #$AD
        jsr emit
        lda #<HELD
        jsr emit
        lda #>HELD
        jsr emit
        tpl T_ZX
        jmp isnum
f_peek: lda #'('
        jsr expect
        jsr expr
        lda ET
        cmp #CONST
        bne @far
        lda #$AD
        jsr absolutely
        tpl T_ZX
        bra @c
@far:   jsr toax
        tpl T_T0
        tpl T_PEEK
@c:     jsr close
        jmp isnum
; instruction A with the address EV
absolutely: jsr emit
        lda EV
        jsr emit
        lda EV+1
        jmp emit
f_char: lda #'('
        jsr expect
        jsr two
        jsr close
        call charat
        jmp isnum
; two arguments: the first in A and X, the second in T0
two:    jsr exprax
        jsr comma
twomore: jsr simple
        bcs @hard
        jsr oper
        bne @on
        jmp tot0                ; just a number or a name
@on:    tpl T_PUSH
        lda #1
        jsr exprm
        jsr toax
        bra @p
@hard:  tpl T_PUSH
        jsr exprax
@p:     tpl T_PULL
        rts
comma:  lda #','
        jmp expect
f_len:  jsr textarg
        call len
        jmp isnum
f_asc:  jsr textarg
        call asc
        jmp isnum
f_val:  jsr textarg
        call val
        jmp isnum
f_stock: jsr textarg
        call stock
        jmp isnum
f_sent: lda #<SENT
        ldx #>SENT
f_word: sta EV
        stx EV+1
        lda #$AD
        jsr absolutely
        inc EV
        lda #$AE
        jsr absolutely
        jmp isnum
f_from: lda #<RFROM
        ldx #>RFROM
        bra f_word
textarg: lda #'('
        jsr expect
        jsr strexpr
        bra close

; ---- texts -------------------------------------------------------------------------------------------------------------

; whether a text comes, C clear if so
istext: jsr peek
        cmp #'"'
        beq @yes
        jsr isalpha
        bcs @no
        jsr word
        bne @tok
        ldx WL
        lda WORD-1,x
        cmp #'$'
        beq @yes
@no:    sec
        rts
@tok:   cmp #F_TEXT
        bcc @no
        cmp #F_END
        rts
@yes:   clc
        rts

; code that leaves the address of a text in A and X
strexpr: jsr strprim
@l:     jsr peek
        cmp #'+'
        bne @r
        inc TI
        tpl T_PUSH
        jsr strprim
        tpl T_PULL
        call strcat
        bra @l
@r:     rts
strprim: jsr istext
        bcs syntax5
        cmp #'"'
        beq l_quote
        lda WTOK
        bne l_fun
        jsr varref
        bcc syntax5
; the address of text X
straddr: jsr strloc
        lda #$A9
        jsr emit
        lda T0
        jsr emit
        lda #$A2
        jsr emit
        lda T0+1
        jmp emit
l_quote: call literal
quoted: inc TI                  ; its length and its letters follow
        ldx TI
        ldy #0
@c:     lda LINE,x
        beq @e
        cmp #'"'
        beq @e
        inx
        iny
        bra @c
@e:     tya
        jsr emit
        ldx TI
@w:     lda LINE,x
        beq @d
        inx
        cmp #'"'
        beq @d
        jsr emit
        bra @w
@d:     stx TI
        rts
l_fun:   ldx WEND
        stx TI
        sec
        sbc #F_TEXT
        asl a
        tax
        jmp (textfuns,x)
syntax5: jmp syntax

; T0 = where text X stands
strloc: lda strlocs,x
        sta T0
        lda strlocs+26,x
        sta T0+1
        rts

textfuns: .word t_chr, t_str, t_left, t_right, t_mid, t_key, t_meter, t_stock, t_heard, t_kept
t_kept: jsr arg
        call kept
        rts
t_heard: call heard
        rts
t_meter: jsr arg
        call metertext
        rts
t_stock: jsr arg
        call stockname
        rts
t_chr:  jsr arg
        call chr
        rts
t_str:  jsr arg
        call str
        rts
t_key:  call keytext
        rts
t_left: jsr textnum
        call left
        rts
t_right: jsr textnum
        call right
        rts
textnum: lda #'('
        jsr expect
        jsr strexpr
        jsr comma
        jsr twomore
        jmp close
t_mid:  lda #'('                ; MID$(text, from) or MID$(text, from, length)
        jsr expect
        jsr strexpr
        jsr comma
        tpl T_PUSH
        jsr exprax
        jsr peek
        cmp #','
        bne @rest
        inc TI
        tpl T_PUSH
        jsr exprax
        bra @c
@rest:  tpl T_PUSH
        lda #$A9
        jsr emit
        lda #STRLEN
        jsr emit
@c:     jsr close
        call mid
        rts

; ---- statements --------------------------------------------------------------------------------------------------------

statements: .word let, s_print, s_input, s_if, s_goto, s_gosub, s_return, s_for, s_next, s_rem, s_end, s_cls, s_at, s_color
        .word s_plot, s_poke, s_out, s_wait, s_dim, s_data, s_read, s_restore, s_on, s_sys, s_end, s_put, s_order, s_station, s_send
        .word s_share, s_ask, s_keep

s_let:
let:    jsr peek
        jsr isalpha
        bcs syntax5
        jsr word
        bne syntax5
        ldx WL
        lda WORD-1,x
        cmp #'$'
        beq l_text
        jsr simple
        bcs l_array
        lda EV
        pha
        lda #'='
        jsr expect
        jsr bump
        bcc l_done
        jsr exprax
        pla
; the number in A and X goes to the zero page at A
storeax: pha
        lda #$85
        jsr emit
        pla
        pha
        jsr emit
        lda #$86
        jsr emit
        pla
        inc a
        jmp emit
l_done:  pla
        rts
l_array: jsr element
        lda #'='
        jsr expect
        jsr simple
        bcs @hard
        jsr oper
        bne @on
        jsr tot0
        bra @st
@on:    tpl T_KEEP
        lda #1
        jsr exprm
        jsr toax
        bra @b
@hard:  tpl T_KEEP
        jsr exprax
@b:     tpl T_BACK
@st:    call store
        rts
l_text:  jsr varref
        phx
        lda #'='
        jsr expect
        jsr strexpr
        plx
; the text at A and X is copied into text X
storetext: lda #$A0
        phx
        jsr emit
        pla
        jsr emit
        call strstore
        rts

; X = X + 1 is one instruction or two. The name is EV; C clear if that is what it was
bump:   lda EV
        sta LV
        lda TI
        pha
        jsr simple
        bcs @no
        lda ET
        cmp #VAR
        bne @no
        lda EV
        cmp LV
        bne @no
        jsr peek
        cmp #'+'
        bne @no
        inc TI
        jsr peek
        cmp #'1'
        bne @no
        inc TI
        jsr peek
        beq @yes
        cmp #':'
        bne @no
@yes:        lda #$E6
        jsr emit
        lda LV
        jsr emit
        lda #$D0
        jsr emit
        lda #2
        jsr emit
        lda #$E6
        jsr emit
        lda LV
        inc a
        jsr emit
        pla
        clc
        rts
@no:    pla
        sta TI
        sec
        rts

s_print: jsr peek
        beq @line
        cmp #':'
        beq @line
        cmp #';'
        beq @semi
        cmp #','
        beq @comma
        jsr istext
        bcs @num
        cmp #'"'
        bne @text
        ; a text by itself is written straight from the program
        ldx TI
@q:     inx
        lda LINE,x
        beq @lit
        cmp #'"'
        bne @q
@s:     inx
        lda LINE,x
        cmp #32
        beq @s
        cmp #'+'
        beq @text
@lit:   call printlit
        jsr quoted
        bra @next
@text:  jsr strexpr
        call printtext
        bra @next
@num:   jsr peek                ; ELSE ends it too
        jsr isalpha
        bcs @n
        lda WTOK
        cmp #K_ELSE
        beq @line
@n:     jsr exprax
        call prnum
@next:  jsr peek
        cmp #';'
        beq @semi
        cmp #','
        bne s_print
@comma: call printtab
@semi:  inc TI
        jsr peek
        beq @r
        cmp #':'
        bne s_print
@r:     rts
@line:  call newline
        rts

s_input: jsr peek
        cmp #'"'
        bne @ask
        call printlit
        jsr quoted
        jsr peek
        cmp #';'
        beq @t
        cmp #','
        bne syntax6
@t:     inc TI
@ask:   call input
        jsr peek
        jsr isalpha
        bcs syntax6
        jsr word
        bne syntax6
        jsr varref
        bcs @text
        phx
        call valline
        pla
        clc
        adc #VARS
        jmp storeax
@text:  jmp storetext
syntax6: jmp syntax

s_if:   lda CP
        sta IFCP
        lda CP+1
        sta IFCP+1
        lda TI
        sta IFTI
        lda NFIX
        sta IFFIX
        stz IFNUM
@part:  lda #3                  ; one condition after another as long as there is only AND between them:
        jsr exprp               ; the first that isn't so settles it
        lda ET                  ; (but two numbers may have no bit in common)
        cmp #COND
        beq @so
        inc IFNUM
        lda IFNUM
        lsr a
        bne @whole
@so:    jsr oper
        cmp #1
        beq @whole
        pha
        jsr unless
        lda NFIX
        sec
        sbc #2
        cmp IFFIX
        beq @first
        tax
        lda FIXES+1,x
        ora #$80
        sta FIXES+1,x
@first: pla
        beq @then1
        ldx WEND2
        stx TI
        bra @part
@whole: lda IFCP                ; no, all of it has to be worked out
        sta CP
        lda IFCP+1
        sta CP+1
        lda IFTI
        sta TI
        lda IFFIX
        sta NFIX
        jsr expr
        jsr unless
@then1:
        jsr peek
        jsr isalpha
        bcs syntax6
        jsr word
        cmp #K_THEN
        beq @then
        cmp #S_GOTO
        bne syntax6
        jmp stat
@then:  lda WEND
        sta TI
        jsr peek
        jsr isdig
        bcs @stat
        jmp s_goto
@stat:  jmp stat

; a jump to somewhere still to come, unless the condition just read is so
unless: jsr tocond
        lda EV
        eor #$20
        jsr emit
        lda #3
        jsr emit
        jsr emitjmp
        jmp fixup

s_goto: lda #$4C
        bra ref
s_gosub: tpl T_DEEP
        lda #$20
; an instruction whose address is that of the line named here
ref:    jsr emit
        jsr peek
        jsr isdig
        bcs syntax6
        jsr number
        ldx REFS+1
        cpx #>REFEND
        bcs e_mem2
        ldy #1
        lda CP
        sta (REFS)
        lda CP+1
        sta (REFS),y
        iny
        lda EV
        sta (REFS),y
        iny
        lda EV+1
        sta (REFS),y
        lda REFS
        clc
        adc #4
        sta REFS
        bcc @e
        inc REFS+1
@e:     lda #0
        jsr emit
        jmp emit
e_mem2: jmp e_mem
s_return: lda #$60
        jmp emit

s_on:   tpl T_DEEP
        jsr exprax              ; count down: at 0 it is this one's turn
        jsr peek
        jsr isalpha
        bcs syntax6
        jsr word
        ldx WEND
        stx TI
        ldy #$4C
        cmp #S_GOTO
        beq @l
        ldy #$20
        cmp #S_GOSUB
        bne syntax6
@l:     phy
        lda #$3A
        jsr emit
        lda #$D0
        jsr emit
        pla
        pha
        cmp #$20
        beq @sub
        lda #3
        jsr emit
        pla
        pha
        jsr ref
        bra @n
@sub:   lda #5                  ; after a GOSUB A must miss the rest: 0 counts down past them all
        jsr emit
        pla
        pha
        jsr ref
        lda #$A9
        jsr emit
        lda #0
        jsr emit
@n:     jsr peek
        cmp #','
        bne @r
        inc TI
        ply
        bra @l
@r:     pla
        rts

s_for:  jsr peek
        jsr isalpha
        bcs syntax7
        jsr word
        bne syntax7
        jsr varref
        bcs syntax7
        phx
        lda #'='
        jsr expect
        jsr exprax
        pla
        pha
        clc
        adc #VARS
        jsr storeax
        jsr peek
        jsr isalpha
        bcs syntax7
        jsr word
        cmp #K_TO
        bne syntax7
        lda WEND
        sta TI
        jsr exprax
        pla
        pha
        ldx #>LIMS
        ldy #<LIMS
        jsr stabs
        lda #1
        sta EV
        stz EV+1
        lda #CONST
        sta ET
        jsr peek
        jsr isalpha
        bcs @one
        jsr word
        cmp #K_STEP
        bne @one
        lda WEND
        sta TI
        jsr expr
@one:   jsr toax
        pla
        pha
        ldx #>STEPS
        ldy #<STEPS
        jsr stabs
        lda #$A2
        jsr emit
        pla
        jsr emit
        call for
        rts
syntax7: jmp syntax
; sta, stx to the table at X Y, place A
stabs:  sty T0
        clc
        adc T0
        sta T0
        stx T0+1
        lda #$8D
        jsr @w
        lda #$8E
        inc T0
@w:     jsr emit
        lda T0
        jsr emit
        lda T0+1
        jmp emit

s_next: jsr peek
        beq @last
        cmp #':'
        beq @last
        jsr isalpha
        bcs syntax7
        jsr word
        bne syntax7
        jsr varref
        bcs syntax7
        phx
        lda #$A2
        jsr emit
        pla
        jsr emit
        call next
        jsr peek
        cmp #','
        bne @r
        inc TI
        bra s_next
@r:     rts
@last:  call nextany
        rts

s_end:  lda #<finish
        ldx #>finish
        jmp emitjmp
s_cls:  call cls
        rts
s_restore: call restore
        rts
s_at:   jsr two
        call goat
        rts
s_color: jsr exprax             ; COLOR light or COLOR light, ground
        jsr peek
        cmp #','
        bne @one
        inc TI
        jsr twomore
        call colour2
        rts
@one:   call colour
        rts
s_plot: jsr two                 ; PLOT x, y or PLOT x, y, colour
        call plotat
        jsr peek
        cmp #','
        bne @p
        inc TI
        jsr exprax
        call plotc
        rts
@p:     call plot
        rts
s_put:  jsr two                 ; PUT x, y, character or PUT x, y, character, colour
        call putat
        jsr comma
        jsr exprax
        jsr peek
        cmp #','
        bne @p
        inc TI
        jsr twomore
        call put2
        rts
@p:     call put
        rts
s_poke: jsr expr
        jsr comma
        lda ET
        cmp #CONST
        bne @far
        lda EV+1
        pha
        lda EV
        pha
        jsr exprax
        pla
        sta EV
        pla
        sta EV+1
        lda #$8D
        jmp absolutely
@far:   jsr toax
        jsr twomore
        call poke
        rts
s_out:  jsr exprax              ; OUT byte or OUT wire, 0 or 1
        jsr peek
        cmp #','
        beq @one
        call outall
        rts
@one:   inc TI
        jsr twomore
        call outone
        rts
s_order: jsr exprax             ; ORDER how many, what, where to
        call many
        jsr comma
        jsr strexpr
        call thing
        jsr comma
        jsr strexpr
        call order
        rts
s_station: jsr exprax           ; STATION this one's number
        call station
        rts
s_send: jsr exprax              ; SEND to whom, what
        call sendto
        jsr comma
        jsr strexpr
        call sendtext
        rts
s_share: jsr two                ; SHARE which, value
        call share
        rts
s_ask:  jsr exprax              ; ASK station
        call askfrom
        rts
s_keep: jsr exprax              ; KEEP which, text
        call lineno
        jsr comma
        jsr strexpr
        call putline
        rts
s_wait: jsr peek
        beq @key
        cmp #':'
        beq @key
        jsr exprax
        call wait
        rts
@key:   call waitkey
        rts
s_sys:  jsr exprax
        call sys
        rts

s_dim:  jsr peek
        jsr isalpha
        bcs syntax7
        jsr word
        bne syntax7
        jsr varref
        bcs syntax7
        cpx #52
        bcs syntax7
        phx
        lda #'('
        jsr expect
        jsr exprax
        jsr peek
        cmp #','
        bne @one
        inc TI
        jsr twomore
        bra @go
@one:   lda #$64                ; stz T0 stz T0+1: no second size
        jsr emit
        lda #T0
        jsr emit
        lda #$64
        jsr emit
        lda #T0+1
        jsr emit
        bra @f
@go:    lda #$E6                ; inc T0: sizes go from 0
        jsr emit
        lda #T0
        jsr emit
@f:     jsr close
        lda #$A0
        jsr emit
        pla
        jsr emit
        call dim
        jsr peek
        cmp #','
        bne @r
        inc TI
        bra s_dim
@r:     rts

; the numbers and texts stand in the program, a jump around them, how many first
s_data: ldy #L_DATA
        lda (BLK),y
        iny
        ora (BLK),y
        bne syntax7             ; one a line
        jsr emitjmp
        jsr fixup
        ldy #L_DATA
        lda CP
        sta (BLK),y
        iny
        lda CP+1
        sta (BLK),y
        lda CP
        pha
        lda CP+1
        pha
        lda #0
        jsr emit
        ldy #0
@l:     phy                     ; a number has a 255 before it, a text its length
        jsr peek
        cmp #'"'
        bne @num
        jsr quoted
        bra @k
@num:   lda #7
        jsr exprp
        lda ET
        cmp #CONST
        bne syntax8
        lda #255
        jsr emit
        lda EV
        jsr emit
        lda EV+1
        jsr emit
@k:     ply
        iny
        jsr peek
        cmp #','
        bne @e
        inc TI
        bra @l
@e:     pla
        sta T0+1
        pla
        sta T0
        tya
        sta (T0)
        ldx NFIX                ; the jump comes out here
        dex
        dex
        stx NFIX
        lda FIXES,x
        sta T0
        lda FIXES+1,x
        sta T0+1
        jmp patch
s_read: jsr peek
        jsr isalpha
        bcs syntax8
        jsr word
        bne syntax8
        ldx WL
        lda WORD-1,x
        cmp #'$'
        beq @text
        jsr simple
        bcs @array
        lda EV
        pha
        call read
        pla
        jsr storeax
        bra @n
@array: jsr element
        call read
        tpl T_T0
        call store
@n:     jsr peek
        cmp #','
        bne @r
        inc TI
        bra s_read
@r:     rts
@text:  jsr varref
        phx
        call readtext
        plx
        jsr storetext
        bra @n
syntax8: jmp syntax

; ---- keywords ----------------------------------------------------------------------------------------------------------

S_LET   = 1
S_PRINT = 2
S_INPUT = 3
S_IF    = 4
S_GOTO  = 5
S_GOSUB = 6
S_RETURN = 7
S_FOR   = 8
S_NEXT  = 9
S_REM   = 10
S_END   = 11
S_CLS   = 12
S_AT    = 13
S_COLOR = 14
S_PLOT  = 15
S_POKE  = 16
S_OUT   = 17
S_WAIT  = 18
S_DIM   = 19
S_DATA  = 20
S_READ  = 21
S_RESTORE = 22
S_ON    = 23
S_SYS   = 24
S_STOP  = 25
S_PUT   = 26
S_ORDER = 27
S_STATION = 28
S_SEND  = 29
S_SHARE = 30
S_ASK   = 31
S_KEEP  = 32
S_LAST  = 32
C_FIRST = 33
C_RUN   = 33
C_LIST  = 34
C_NEW   = 35
C_LOAD  = 36
C_SAVE  = 37
C_HELP  = 38
C_FREE  = 39
C_FILES = 40
C_KILL  = 41
C_LAST  = 41
K_THEN  = 42
K_ELSE  = 43
K_TO    = 44
K_STEP  = 45
K_AND   = 46
K_OR    = 47
K_XOR   = 48
K_MOD   = 49
F_FIRST = 50
F_ABS   = 50
F_SGN   = 51
F_RND   = 52
F_PEEK  = 53
F_KEY   = 54
F_HELD  = 55
F_TIME  = 56
F_IN    = 57
F_CHAR  = 58
F_NOT   = 59
F_LEN   = 60
F_ASC   = 61
F_VAL   = 62
F_SQR   = 63
F_SIN   = 64
F_COS   = 65
F_WIDTH = 66
F_HEIGHT = 67
F_METER = 68
F_LINK  = 69
F_STOCK = 70
F_SENT  = 71
F_FROM  = 72
F_SHARED = 73
F_TEXT  = 74
F_CHR   = 74
F_STR   = 75
F_LEFT  = 76
F_RIGHT = 77
F_MID   = 78
F_KEYT  = 79
F_METERT = 80
F_STOCKT = 81
F_HEARDT = 82
F_KEPT  = 83
F_END   = 84

keywords: .word ka, kn, kc, kd, ke, kf, kg, kh, ki, kn, kk, kl, km, kn, ko, kp, kn, kr, ks, kt, kn, kv, kw, kx, kn, kn
; the rest of the word, and its token with the highest bit
ka:     .byte "SK", S_ASK+128, "ND", K_AND+128, "BS", F_ABS+128, "T", S_AT+128, "SC", F_ASC+128, 0
kc:     .byte "OS", F_COS+128, "LS", S_CLS+128, "OLOR", S_COLOR+128, "OLOUR", S_COLOR+128, "HAR", F_CHAR+128, "HR$", F_CHR+128, 0
kd:     .byte "IM", S_DIM+128, "ATA", S_DATA+128, 0
ke:     .byte "LSE", K_ELSE+128, "ND", S_END+128, 0
kf:     .byte "OR", S_FOR+128, "ROM", F_FROM+128, "REE", C_FREE+128, "ILES", C_FILES+128, 0
kg:     .byte "OTO", S_GOTO+128, "OSUB", S_GOSUB+128, 0
kh:     .byte "EIGHT", F_HEIGHT+128, "ELD", F_HELD+128, "EARD$", F_HEARDT+128, "ELP", C_HELP+128, 0
ki:     .byte "F", S_IF+128, "NPUT", S_INPUT+128, "N", F_IN+128, 0
kk:     .byte "EY", F_KEY+128, "EY$", F_KEYT+128, "EEP", S_KEEP+128, "EPT$", F_KEPT+128, "ILL", C_KILL+128, 0
kl:     .byte "ET", S_LET+128, "IST", C_LIST+128, "OAD", C_LOAD+128, "EN", F_LEN+128, "EFT$", F_LEFT+128, "INK", F_LINK+128, 0
km:     .byte "OD", K_MOD+128, "ID$", F_MID+128, "ETER", F_METER+128, "ETER$", F_METERT+128, 0
kn:     .byte "EXT", S_NEXT+128, "OT", F_NOT+128, "EW", C_NEW+128, 0
ko:     .byte "R", K_OR+128, "RDER", S_ORDER+128, "UT", S_OUT+128, "N", S_ON+128, 0
kp:     .byte "UT", S_PUT+128, "RINT", S_PRINT+128, "LOT", S_PLOT+128, "OKE", S_POKE+128, "EEK", F_PEEK+128, 0
kr:     .byte "ETURN", S_RETURN+128, "ND", F_RND+128, "EM", S_REM+128, "EAD", S_READ+128, "UN", C_RUN+128
        .byte "ESTORE", S_RESTORE+128, "IGHT$", F_RIGHT+128, 0
ks:     .byte "IN", F_SIN+128, "TEP", K_STEP+128, "GN", F_SGN+128, "TOP", S_STOP+128, "YS", S_SYS+128, "QR", F_SQR+128, "TR$", F_STR+128
        .byte "AVE", C_SAVE+128, "TOCK", F_STOCK+128, "TOCK$", F_STOCKT+128, "ENT", F_SENT+128, "END", S_SEND+128, "TATION", S_STATION+128, "HARE", S_SHARE+128, "HARED", F_SHARED+128, 0
kt:     .byte "HEN", K_THEN+128, "O", K_TO+128, "IME", F_TIME+128, 0
kv:     .byte "AL", F_VAL+128, 0
kw:     .byte "IDTH", F_WIDTH+128, "AIT", S_WAIT+128, 0
kx:     .byte "OR", K_XOR+128, 0

strlocs: .byte <(STRS+0*48), <(STRS+1*48), <(STRS+2*48), <(STRS+3*48), <(STRS+4*48), <(STRS+5*48), <(STRS+6*48)
        .byte <(STRS+7*48), <(STRS+8*48), <(STRS+9*48), <(STRS+10*48), <(STRS+11*48), <(STRS+12*48), <(STRS+13*48)
        .byte <(STRS+14*48), <(STRS+15*48), <(STRS+16*48), <(STRS+17*48), <(STRS+18*48), <(STRS+19*48), <(STRS+20*48)
        .byte <(STRS+21*48), <(STRS+22*48), <(STRS+23*48), <(STRS+24*48), <(STRS+25*48)
        .byte >(STRS+0*48), >(STRS+1*48), >(STRS+2*48), >(STRS+3*48), >(STRS+4*48), >(STRS+5*48), >(STRS+6*48)
        .byte >(STRS+7*48), >(STRS+8*48), >(STRS+9*48), >(STRS+10*48), >(STRS+11*48), >(STRS+12*48), >(STRS+13*48)
        .byte >(STRS+14*48), >(STRS+15*48), >(STRS+16*48), >(STRS+17*48), >(STRS+18*48), >(STRS+19*48), >(STRS+20*48)
        .byte >(STRS+21*48), >(STRS+22*48), >(STRS+23*48), >(STRS+24*48), >(STRS+25*48)

        .include "basic_run.s"
programs: .include "programs.s"
        .byte 0

        .org $FFF9
AUTO:   .byte STARTS            ; 0 has the first program start by itself, 1 what the store has for this station
        .word break, reset, called
