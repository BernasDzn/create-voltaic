; What the lines call as they run, and the editor. A number is in A (low) and X (high), a second one in T0; a text is the
; address of its length, with its letters behind it.

; ---- the screen --------------------------------------------------------------------------------------------------------

; waits until it is done with clearing or moving up
settle: bit COL
        bmi settle
        rts

; writes the character A
putw:   bit COL
        bmi putw
        sta CH
        pha
        lda COL
        asl a
        beq @e
        pla
        rts
@e:     pla
        phx
        jsr landed
        plx
        rts

; X characters from (S0),Y on
prints: cpx #0
        beq @r
@l:     lda (S0),y
@w:     bit COL
        bmi @w
        sta CH
        iny
        lda COL
        asl a
        beq @edge
@n:     dex
        bne @l
@r:     rts
@edge:  dey
        lda (S0),y
        iny
        phx
        jsr landed
        plx
        bra @n

; the cursor stands on the left after character A: was that a new line, or did the last one go on in the next row?
landed: cmp #12
        beq wiped
        cmp #8
        beq @r
        cmp #13
        beq @new
        jsr nextrow
        lda #1
        sta WRAPS,x
@r:     rts
@new:   jsr nextrow
        stz WRAPS,x
        rts
nextrow: lda ROW
        and #$7F
        cmp CROW
        bne @m
        inc WTOP                ; the same row: all has moved up
@m:     sta CROW
; the place in WRAPS of row A
flag:   clc
        adc WTOP
        and #63
        tax
        rts

wiped:  stz CROW
        stz WTOP
        ldx #31
@l:     stz WRAPS,x
        stz WRAPS+32,x
        dex
        bpl @l
        rts

cls:    lda #12
        bra putw
newline: lda #13
        bra putw
; a new line unless it is one
fresh:  jsr settle
        lda COL
        bne newline
        rts

; the text that follows the call, up to a 0
say:    pla
        sta PTR
        pla
        sta PTR+1
@l:     inc PTR
        bne @m
        inc PTR+1
@m:     lda (PTR)
        beq @e
        jsr putw
        bra @l
@e:     lda PTR+1
        pha
        lda PTR
        pha
        rts

; the text that follows the call, its length first
printlit: pla
        sta S0
        pla
        sta S0+1
        inc S0
        bne @m
        inc S0+1
@m:     lda (S0)
        tax
        clc
        adc S0
        tay
        lda S0+1
        adc #0
        pha
        phy
        ldy #1
        bra prints

prnum:  jsr str
printtext: sta S0
        stx S0+1
        lda (S0)
        tax
        ldy #1
        bra prints

printtab: jsr settle
        lda COL
        and #7
        eor #7
        inc a
        tax
@l:     lda #32
        jsr putw
        dex
        bne @l
        rts

goat:   jsr settle
        cmp COLS
        bcs range
        sta COL
        lda T0
        cmp ROWS
        bcs range
        sta ROW
        sta CROW
        rts
range:  jmp e_range

colour2: pha
        lda T0
        asl a
        asl a
        asl a
        asl a
        sta INKV
        pla
colour: and #15
        sta N0
        lda INKV
        and #$F0
        ora N0
        sta INKV
        jsr settle
        sta INK
        rts

charat: jsr settle
        ldy COL
        phy
        ldy ROW
        phy
        sta COL
        lda T0
        sta ROW
        lda CH
        ply
        sty ROW
        ply
        sty COL
        ldx #0
        rts

; PLOT: four points in a place, by the characters 128 to 143. What lies outside isn't there
plotat: stz PM
        ldy T0+1
        bne @r
        cpx #0
        bne @r
        ldx #0
        lsr a
        bcc @l
        inx
@l:     cmp COLS
        bcs @r
        sta GX
        lda T0
        lsr a
        bcc @u
        inx
        inx
@u:     cmp ROWS
        bcs @r
        sta GY
        lda bits,x
        sta PM
@r:     rts

; PUT: a character somewhere, without moving the cursor
putat:  stz PM
        cpx #0
        bne @r
        cmp COLS
        bcs @r
        sta GX
        lda T0+1
        bne @r
        lda T0
        cmp ROWS
        bcs @r
        sta GY
        inc PM
@r:     rts
put2:   tax
        lda T0
        and #15
        sta N0
        lda INKV
        and #$F0
        ora N0
        jsr settle
        sta INK
        txa
        jsr put
        lda INKV
        sta INK
        rts
put:    ldx PM
        beq @r
        jsr settle
        ldx COL
        ldy ROW
        pha
        lda GX
        ora #$80
        sta COL
        lda GY
        sta ROW
        pla
        sta CH
        sty ROW
        stx COL
@r:     rts

plot:   lda #0
        bra plots
plotc:  and #15                 ; in black: takes it away
        beq @k
        sta N0
        lda INKV
        and #$F0
        ora N0
        jsr settle
        sta INK
        lda #0
        jsr plots
        lda INKV
        sta INK
        rts
@k:     lda #$FF
plots:  sta N1
        lda PM
        beq @r
        jsr settle
        ldy COL
        phy
        ldy ROW
        phy
        lda GX
        ora #$80
        sta COL
        lda GY
        sta ROW
        lda CH
        cmp #144
        bcs @n
        cmp #128
        bcs @is
@n:     lda #128                ; no points here yet
@is:    bit N1
        bmi @away
        ora PM
        bra @w
@away:  ora PM
        eor PM
@w:     sta CH
        ply
        sty ROW
        ply
        sty COL
@r:     rts

; ---- the wires -----------------------------------------------------------------------------------------------------------

outall: sta OUTS
        sta WIRES
        rts
outone: dec a
        cmp #8
        bcs range
        tax
        lda bits,x
        trb OUTS
        ldy T0
        beq @z
        tsb OUTS
@z:     lda OUTS
        sta WIRES
        rts
bits:   .byte 1, 2, 4, 8, 16, 32, 64, 128
wirein: tax
        beq @all
        dex
        cpx #8
        bcs range
        lda bits,x
        ldx #0
        and WIRES
        beq @r
        lda #1
@r:     rts
@all:   lda WIRES
        rts

; ---- the ports ---------------------------------------------------------------------------------------------------------------

; what line A of the meters says, as a number
meter:  jsr mline
@l:     ldx METERS+1
        lda METERS
        cpx METERS+1            ; (it may just be changing)
        bne @l
        rts
metertext: jsr mline
        jsr temp
        ldy METERS+2
@c:     lda METERS+2,y
        sta (S1),y
        dey
        bpl @c
        jmp made
mline:  dec a
        cmp #32
        bcs range2
        sta METERS+PAGE
        sta METERS+THERE
        cmp METERS+THERE
        beq p_r
e_port: jsr error
        .byte "NO SUCH PORT", 0
range2: jmp e_range

linkin: jsr channel
        lda LINKS,y
        ldx #0
        rts
linkout: jsr channel
        lda T0
        cmp #16
        bcc @s
        lda #15                 ; (whatever is so counts as full)
@s:     sta LINKS+16,y
p_r:    rts
channel: dec a
        cmp #16
        bcs range2
        tay
        lda #0
        sta LINKS+PAGE
        sta LINKS+THERE
        cmp LINKS+THERE
        bne e_port
        rts

stock:  ldy #1
        jsr onpage
        lda #1
; asks for A and waits for the answer
ask:    stz STOCKS+PAGE
        sta STOCKS
@w:     lda STOCKS
        bne @w
        lda STOCKS+1
        ldx STOCKS+2
        rts
many:   sta MANY
        stx MANY+1
        rts
thing:  ldy #1
; the text A X goes on page Y
onpage: sta S0
        stx S0+1
        sty STOCKS+PAGE
        sty STOCKS+THERE
        cpy STOCKS+THERE
        bne e_port
        lda (S0)
        tay
@c:     lda (S0),y
        sta STOCKS,y
        dey
        bpl @c
        rts
order:  ldy #2
        jsr onpage
        lda MANY
        ldx MANY+1
        ldy #2
        jsr askfor
        sta SENT
        stx SENT+1
        rts
; Y, with the number A X
askfor: stz STOCKS+PAGE
        sta STOCKS+1
        stx STOCKS+2
        tya
        bra ask
stockname: phx
        pha
        ldy #1
        sty STOCKS+PAGE
        sty STOCKS+THERE
        cpy STOCKS+THERE
        bne e_port
        pla
        plx
        ldy #3
        jsr askfor
        jsr temp
        lda #1
        sta STOCKS+PAGE
        ldy STOCKS
@c:     lda STOCKS,y
        sta (S1),y
        dey
        bpl @c
        jmp made

; ---- the radio ---------------------------------------------------------------------------------------------------------------
;
; All computers are on one frequency and take turns. A message is: ones for LEAD beats, the two marks, whom it is for (0 for all),
; whom it is from, its number, how long it is, its letters, two sums. Whom it is for answers with the same number and the highest
; bit up. Who hears no answer sends it again, and who has it already only answers again.

LEAD    = 4             ; sixteenths of a second
TAIL    = 3
MARK1   = $AA
MARK2   = $4D

; is there a radio card? One that has just been reset can take a byte and has none
radio:  jsr hush
        stz RCARD
.if RADIO
        lda RSET
        cmp #$60
        bne quit
        inc RCARD
.endif
        rts
; there is no message
hush:   stz RHEAD
        stz RTAIL
forget: ldx #15
@l:     stz LASTS,x
        dex
        bpl @l
        rts
.if WIRED
quit = p_r3
open = p_r3
station = e_net
.endif
.if RADIO
; whatever it does is over
quit:   stz RON
        lda RCARD
        beq p_r3
        stz RSET
        stz RCTL
        rts

station: tay
        txa
        bne e_range3
        lda RCARD
        beq e_net
        sty STATION
        lda BEAT                ; (so that others don't take its next message for one from before it was switched off)
        and #$7F
        sta RNEXT
        jsr hush
        jsr quit
; from now on a call finds the processor
open:   lda RCARD
        beq p_r3
        cli
        rts
.endif
p_r3:   rts
e_range3: jmp e_range
e_net:  jsr error
        .byte "NOT CONNECTED", 0

; the oldest message, taken away, or an empty text. RFROM is whom it is from, or 0
heard:  lda RCARD
        ora NCARD
        beq e_net
        jsr intake
        jsr temp
        lda #0
        sta (S1)
        stz RFROM
        stz RFROM+1
        lda RHEAD
        cmp RTAIL
        beq @r
        jsr place
        ldy #1
        lda (S0),y
        sta RFROM
        lda S0
        ora #3
        sta S0
        lda (S0)
        tay
@c:     lda (S0),y
        sta (S1),y
        dey
        bpl @c
        lda RHEAD
        inc a
        and #7
        sta RHEAD
@r:     jmp made
; S0 = where place A of MAIL is
place:  jsr where64
        sta S0
        stx S0+1
        rts
where64: tay                    ; A times 64
        lsr a
        lsr a
        clc
        adc #>MAIL
        tax
        tya
        lsr a
        ror a
        ror a
        and #$C0
        rts

; SEND: whom to, then the text. SENT says whether it got there
sendto: cpx #0
        bne e_range3
        sta RDEST
        rts
sendtext: sta SNDP
        stx SNDP+1
        sta S0
        stx S0+1
        stz SENT
        stz SENT+1
        lda RCARD
        ora NCARD
        beq e_net
        lda (S0)
        cmp #STRLEN+1
        bcs @long
        jsr nextnum
        lda NCARD               ; by the cable, and if it isn't on that by radio
        beq @air
        lda #0
        jsr head
        lda (S0)
        tay
@c:     lda (S0),y
        sta NET+3,y
        dey
        bpl @c
        lda #ONEPAGE
        jsr over_
        bne @sent
@air:
.if RADIO
        lda RCARD
        beq @sent
        lda STATION
        bne @on
        lda NCARD
        bne @sent
        jsr error
        .byte "NO STATION", 0
.endif
@sent:  rts
@long:  jmp e_long
.if RADIO
@on:    sei
        lda #5
        sta RTRY
@try:   jsr quiet
        bcs @done
        lda SNDP
        sta RP
        lda SNDP+1
        sta RP+1
        lda RDEST
        sta RTO
        lda RNEXT
        sta RSEQ
        jsr onair
        lda RDEST
        beq @ok
        ldx #28                 ; an answer? (it has a second and a half to begin: a relay lets the other one go first)
@wait:  lda #5
        jsr listen
        bcs @next
        lda (RP)
        cmp STATION
        bne @other
        ldy #1
        lda (RP),y
        cmp RDEST
        bne @other
        iny
        lda (RP),y
        eor RNEXT
        cmp #$80
        beq @ok
@other: ldy #1
        lda (RP),y
        cmp STATION
        bne @else
        dec RTRY                ; its own message, from a relay that passes it on: that takes time, there and back
        beq @done
        ldx #80
        bra @wait
@else:  jsr keepit              ; (something else)
@next:  dec RTRY
        bne @try
        bra @done
@ok:    inc SENT
@done:  jsr quit
        bra open

; waits until nobody has sent for a moment, which is never the same; what is sent until then is heard. C set if it takes too long
quiet:  lda #8
        sta RWAIT
@a:     lda #1
        sta RSET
        ldx RTRY
        lda BEAT
@m:     clc
        adc STATION
        dex
        bne @m
        and #7
        inc a
        inc a
        tax
@l:     lda #1
        phx
        jsr beats
        plx
        lda RSET
        and #8
        bne @busy
        dex
        bne @l
        clc
        rts
@busy:  dec RWAIT
        beq @no
        ldx #8
        lda #4
        jsr listen
        bcs @a
        jsr keepit
        bra @a
@no:    sec
        rts

; sends the text at RP to RTO, as number RSEQ
onair:  lda #2
        sta RSET
        dec a
        sta RON
        sta RCTL
        lda #LEAD
        jsr beats
        lda #MARK1
        jsr rput
        lda #MARK2
        jsr rput
        stz RS1
        stz RS2
        lda RTO
        jsr rput
        lda STATION
        jsr rput
        lda RSEQ
        jsr rput
        lda (RP)
        tax
        jsr rput
        ldy #1
@c:     dex
        bmi @e
        lda (RP),y
        jsr rput
        iny
        bra @c
@e:     lda RS1
        ldx RS2
        jsr rput
        txa
        jsr rput
@w:     lda RSET
        and #$20
        beq @w
        lda #TAIL               ; (the last of it is still on its way to the sender)
        jsr beats
        stz RON
        stz RCTL
        stz RSET
        rts
rput:   bit RSET
        bvc rput
        sta RDATA
        clc
        adc RS1
        sta RS1
        clc
        adc RS2
        sta RS2
        rts

; a byte that comes, or C set if the signal goes
rbyte:  lda RSET
        bmi @g
        and #8
        bne rbyte
        sec
        rts
@g:     lda RDATA
        clc
        rts

; Listens for a message for X sixteenths of a second, until A of them are left without needing a signal. It is put into the next
; place of MAIL. C set if none came, or not whole
listen: sta RPAT
        phx
        lda RTAIL
        jsr where64
        sta RP
        stx RP+1
        plx
        lda #1
        sta RSET
@hunt:  lda RSET
        bmi @got
        ldy BEAT
        cpy RLIM
        beq @hunt
        sty RLIM
        dex
        beq @no
        cpx RPAT
        bcs @hunt
        and #8
        bne @hunt
@no:    sec
        rts
@got:   lda RDATA
@m1:    cmp #MARK1
        bne @hunt
        jsr rbyte
        bcs @no
        cmp #MARK2
        bne @m1
        ldy #0
        sty RS1
        sty RS2
        lda #4
        sta RLEN
@b:     lda RSET                ; (no more than 46 cycles a byte)
        bmi @in
        and #8
        bne @b
        bra @no
@in:    lda RDATA
        sta (RP),y
        clc
        adc RS1
        sta RS1
        clc
        adc RS2
        sta RS2
        iny
        cpy RLEN
        bne @b
        cpy #4
        bne @sum
        dey
        lda (RP),y              ; now it says how much there is
        beq @sum
        iny
        cmp #STRLEN+1
        bcs @no
        adc #4
        sta RLEN
        bra @b
@sum:   jsr rbyte
        bcs @no
        cmp RS1
        bne @no
        jsr rbyte
        bcs @no
        cmp RS2
        bne @no
        clc
        rts

; a message has come: is it for this one, and is it new? Then it is kept, if there is room, and answered
keepit:
.if RELAYS
        lda STATION
        beq @r
.endif
        lda (RP)
        beq @mine
        cmp STATION
        bne @r
@mine:  ldy #1
        lda (RP),y
        sta RTO
        and #15
        tax
        iny
        lda (RP),y
        sta RSEQ
        bmi @r                  ; (an answer nobody waits for any more)
        cmp LASTS,x
        beq @again
        lda RTAIL
        inc a
        and #7
        cmp RHEAD
        beq @r                  ; no room: whoever sent it will do so again
        sta RTAIL
        lda RSEQ
        sta LASTS,x
@again: lda (RP)
        beq @r
        ldy #20                 ; once the other one is off the air
@g:     lda #1
        jsr beats
        dey
        beq @r
        lda RSET
        and #8
        bne @g
        lda #<@none
        sta RP
        lda #>@none
        sta RP+1
        lda RSEQ
        ora #$80
        sta RSEQ
        jmp onair
@none:  .byte 0
@r:     rts

; A carrier has come up, and the processor is called (/IRQ). While it waits for a key or a sixteenth of a second, which call it in
; the same way, it asks for this with `calls`, and A is what it waits for
called: pha
        lda RCARD
        bne @is
        pla
        jmp break
@is:    inc RCAME
        stz RCTL                ; (that ends the call)
        lda STATION
.if RELAYS
        beq relay
.endif
        beq answered
        phx
        phy
        ldx #8                  ; (the receiver takes a moment to find out how strong it is)
        lda #4
        jsr listen
        bcs over
        jsr keepit
over:   jsr quit
        ply
        plx
answered: pla
        rti
.endif

; the number of the next message, or request
nextnum: lda RNEXT
        inc a
        and #$7F
        bne @n
        inc a
@n:     sta RNEXT
        rts
; waits A sixteenths of a second, the first of them short
beats:  tax
@l:     lda BEAT
@s:     cmp BEAT
        beq @s
        dex
        bne @l
        rts

.if RELAYS
; Station 0 of a relay hears what is for others, and says it again for those too far away to have heard it: once, and not what they
; have answered already. It hands on the answers the same way, and whoever sent the message hears both.

AGAIN   = 40            ; sixteenths of a second after which the same message is somebody's next try, and not another relay's echo

relay:  phx
        phy
        ldx #8
        lda #4
        jsr listen
        bcs over
        lda BEAT                ; LASTS has the last eight here: whom from, what number
        sec
        sbc RSAID
        tax
        lda HOURS
        sbc RSAID+1
        bne @old
        cpx #AGAIN
        bcc @still
@old:   jsr forget
@still: ldy #1
        lda (RP),y
        sta RDEST
        iny
        lda (RP),y
        sta RSEQ
        ldx #14
@look:  lda LASTS,x
        cmp RDEST
        bne @n
        lda LASTS+1,x
        cmp RSEQ
        beq over
@n:     dex
        dex
        bpl @look
        lda RNEXT
        inc a
        inc a
        and #14
        sta RNEXT
        tax
        lda RDEST
        sta LASTS,x
        lda RSEQ
        sta LASTS+1,x
        lda (RP)
        sta RTO
        lda RP                  ; it stays in MAIL, where HEARD$ finds it. If nobody reads those the oldest goes
        ora #3
        sta SNDP
        lda RP+1
        sta SNDP+1
        lda RTAIL
        inc a
        and #7
        sta RTAIL
        cmp RHEAD
        bne @room
        inc a
        and #7
        sta RHEAD
@room:  lda RSEQ
        bmi @say
        lda RTO
        beq @say
        ldx #13                 ; does the one it is for answer by itself?
        lda #8
        jsr listen
        bcs @say
        lda (RP)
        cmp RDEST
        bne @say
        ldy #1
        lda (RP),y
        cmp RTO
        bne @say
        iny
        lda (RP),y
        eor RSEQ
        cmp #$80
        beq @over
@say:   lda #1
        sta RTRY
        jsr quiet
        bcs @over
        lda SNDP
        sta RP
        lda SNDP+1
        sta RP+1
        lda RDEST
        sta STATION             ; (it speaks for that one)
        jsr onair
        stz STATION
        lda BEAT
        sta RSAID
        lda HOURS
        sta RSAID+1
@over:  jmp over
.endif

.if WIRED
called: pla
        jmp break
calls = p_r3
.endif
.if RADIO
calls:  ldx RCARD
        beq @r
        stz HELD
        cli
        nop
        sei
        sta HELD
@r:     rts
.endif

.include "basic_net.s"

; ---- keys and time ---------------------------------------------------------------------------------------------------------

; the key struck, or 0
getkey: ldx #0
        lda KEYT
        bmi caps
        lda #0
        rts
; letters come as capitals, small with SHIFT
caps:   and #$7F
        cmp #'A'
        bcc @r
        cmp #'z'+1
        bcs @r
        cmp #'a'
        bcs @f
        cmp #'Z'+1
        bcs @r
@f:     eor #$20
@r:     rts

waitkey: php
        sei
        lda #1
        sta HELD
@w:     stz RCAME
        wai
        lda #1
        jsr calls
        lda RCAME
        bne @w
        stz HELD
        plp
        rts

time:   ldx HOURS
        lda BEAT
        cpx HOURS
        bne time
        rts

wait:   sta N0
        stx N0+1
        ora N0+1
        beq @r
        php
        sei
        lda #2
        sta HELD
        lda BEAT
@l:     stz RCAME
        wai
        lda #2
        jsr calls
        lda RCAME
        bne @l
        lda BEAT
        lda N0
        bne @d
        dec N0+1
@d:     dec N0
        bne @l
        lda N0+1
        bne @l
        stz HELD
        plp
@r:     rts

; ---- numbers -------------------------------------------------------------------------------------------------------------

negate: eor #$FF
        clc
        adc #1
        tay
        txa
        eor #$FF
        adc #0
        tax
        tya
        rts
invert: eor #$FF
        tay
        txa
        eor #$FF
        tax
        tya
        rts
absolute: cpx #$80
        bcs negate
        rts
sign:   cpx #$80
        bcs @minus
        stx N0
        ora N0
        beq @r
        lda #1
@r:     ldx #0
        rts
@minus: lda #$FF
        tax
        rts

; N2 times N3: A is the high byte, N2 the low one. By the squares of their sum and difference
mul8:   lda N2
        sec
        sbc N3
        bcs @p
        eor #$FF
        adc #1
@p:     tay
        lda N2
        clc
        adc N3
        tax
        bcs @big
        lda squares,x
        sec
        sbc squares,y
        sta N2
        lda squareh,x
        sbc squareh,y
        rts
@big:   lda squares+256,x
        sec
        sbc squares,y
        sta N2
        lda squareh+256,x
        sbc squareh,y
        rts

multiply: sta N0
        sta N2
        stx N0+1
        lda T0
        sta N3
        jsr mul8
        ldy N2
        sty N1
        ldx N0+1                ; the high bytes add to the high byte
        beq @b
        sta N1+1
        stx N2
        jsr mul8
        lda N1+1
        clc
        adc N2
@b:     ldx T0+1
        beq @c
        sta N1+1
        stx N3
        lda N0
        sta N2
        jsr mul8
        lda N1+1
        clc
        adc N2
@c:     tax
        lda N1
        rts

; N0 by T0, both without a sign: N0 the quotient, N1 the rest
udiv:   lda T0+1
        bne @wide
        lda T0
        beq e_zero
        ldx #16
        ldy N0+1
        bne @go
        ldy N0                  ; a small one: its high byte needs no going through
        sty N0+1
        stz N0
        ldx #8
@go:    lda #0
        stz N1+1
@l:     asl N0
        rol N0+1
        rol a
        bcs @s
        cmp T0
        bcc @n
@s:     sbc T0
        inc N0
@n:     dex
        bne @l
        sta N1
        ldy T0                  ; (a small one leaves its quotient in one byte)
        rts
@wide:  lda N0+1
        sta N1
        stz N1+1
        stz N0+1
        ldx #8
@w:     asl N0
        rol N1
        rol N1+1
        lda N1
        sec
        sbc T0
        tay
        lda N1+1
        sbc T0+1
        bcc @x
        sta N1+1
        sty N1
        inc N0
@x:     dex
        bne @w
        rts
e_zero: jsr error
        .byte "DIVISION BY ZERO", 0

; both positive, the sign of the quotient in NEG, that of T0 in NEG+... on the stack
signs:  ldy T0+1
        sty NEG
        bpl @a
        pha
        phx
        lda T0
        ldx T0+1
        jsr negate
        sta T0
        stx T0+1
        plx
        pla
@a:     cpx #$80
        bcc @b
        jsr negate
        sec
@b:     sta N0
        stx N0+1
        lda #0
        ror a                   ; the sign of A X
        rts
divide: jsr signs
        eor NEG
        sta NEG
        jsr udiv
        lda N0
        ldx N0+1
        bit NEG
        bpl @r
        jmp negate
@r:     rts
; what is left goes from 0 up to the divisor, also below zero
modulo: jsr signs
        pha
        jsr udiv
        pla
        bpl @plus
        lda N1                  ; below zero: the divisor less the rest, if there is one
        ora N1+1
        beq @plus
        sec
        lda T0
        sbc N1
        sta N1
        lda T0+1
        sbc N1+1
        sta N1+1
@plus:  lda N1
        ldx N1+1
        rts

; 1 to A X
random: sta N0
        stx N0+1
        lda SEED+1
        lsr a
        lda SEED
        ror a
        eor SEED+1
        sta SEED+1
        ror a
        eor SEED
        sta SEED
        eor SEED+1
        sta SEED+1
        cpx #0
        bne @wide
        lda N0                  ; the seed as a fraction, times N0
        sta N3
        lda SEED
        sta N2
        jsr mul8
        sta N1
        lda SEED+1
        sta N2
        jsr mul8
        tax
        lda N2
        clc
        adc N1
        bcc @c
        inx
@c:     txa
        ldx #0
@up:    inc a
        bne @r
        inx
@r:     rts
@wide:  bmi @no
        stx T0+1
        lda N0
        sta T0
        lda SEED
        sta N0
        lda SEED+1
        sta N0+1
        jsr udiv
        lda N1
        ldx N1+1
        bra @up
@no:    jmp e_range

; the whole part of the square root, bit by bit from the top
root:   cpx #$80
        bcs @no
        sta N0
        stx N0+1
        stz N1                  ; the root so far
        lda #128
        sta N1+1                ; the bit
@l:     lda N1
        ora N1+1
        sta N2
        sta N3
        pha
        jsr mul8
        cmp N0+1
        bne @c
        lda N0
        cmp N2
        bcs @in
        bra @out
@c:     bcs @out
@in:    pla
        sta N1
        pha
@out:   pla
        lsr N1+1
        bne @l
        lda N1
        ldx #0
        rts
@no:    jmp e_range

; the sine of A X degrees in hundredths
cosine: clc
        adc #90
        bcc sine
        inx
sine:   sta N0
        stx N0+1
        cpx #0
        beq @in
        dex
        bne @far
        cmp #<360
        bcc @turn
@far:   ldx #>360               ; somewhere in the first turn
        stx T0+1
        ldx #<360
        stx T0
        ldx N0+1                ; (its high byte again)
        jsr modulo
        sta N0
        cpx #0
        beq @in
@turn:  lda N0                  ; 256 to 359: as far below 360
        eor #$FF
        sec
        adc #<360
        bra @minus
@in:    lda N0
        cmp #181
        bcc @half
        sbc #180
@minus: jsr @half
        eor #$FF
        inc a
        beq @r
        ldx #$FF
@r:     rts
@half:  cmp #91
        bcc @q
        eor #$FF
        sec
        adc #180
@q:     tax
        lda sines,x
        ldx #0
        rts
sines:  .byte 0, 2, 3, 5, 7, 9, 10, 12, 14, 16, 17, 19, 21, 22, 24, 26, 28, 29, 31, 33, 34, 36, 37, 39, 41, 42, 44, 45, 47, 48, 50, 52, 53, 54, 56, 57, 59, 60, 62, 63, 64, 66, 67, 68, 69, 71
        .byte 72, 73, 74, 75, 77, 78, 79, 80, 81, 82, 83, 84, 85, 86, 87, 87, 88, 89, 90, 91, 91, 92, 93, 93, 94, 95, 95, 96, 96, 97, 97, 97, 98, 98, 98, 99, 99, 99, 99, 100, 100, 100, 100, 100, 100

; ---- arrays ----------------------------------------------------------------------------------------------------------------

; element A X of array Y: PTR is where it is
place1: sta N0
        cmp COUNTS,y
        txa
        sbc COUNTS+1,y
        bcs @out
        txa
        asl N0
        rol a
        tax
        lda N0
        adc ARRS,y
        sta PTR
        txa
        adc ARRS+1,y
        sta PTR+1
        rts
@out:   lda ARRS+1,y            ; one that wasn't DIMmed has eleven, 0 to 10
        bne e_range
        pha
        lda N0
        pha
        phx
        phy
        stz T0
        stz T0+1
        bra auto
place2: cpx #0
        bne e_range
        cmp COUNTS,y
        bcs @out
        ldx T0+1
        bne e_range
        ldx T0
        sta N2
        txa
        cmp SIZES,y
        bcs @out
        lda SIZES,y
        sta N3
        phy
        jsr mul8
        ply
        tax
        lda N2
        clc
        adc T0
        bcc @c
        inx
@c:     asl a
        sta N0
        txa
        rol a
        tax
        lda N0
        adc ARRS,y
        sta PTR
        txa
        adc ARRS+1,y
        sta PTR+1
        rts
@out:   ldx ARRS+1,y
        bne e_range
        phx
        pha
        lda T0
        pha
        phy
        lda #11
        sta T0
        stz T0+1
        lda #10
        ldx #0
        jsr dim
        ply
        pla
        sta T0
        pla
        plx
        bra place2
auto:   lda #10
        ldx #0
        jsr dim
        ply
        plx
        pla
        sta N0
        pla
        lda N0
        jmp place1
e_range: jsr error
        .byte "OUT OF RANGE", 0

fetch:  ldy #1
        lda (PTR),y
        tax
        lda (PTR)
        rts
store:  lda T0
        sta (PTR)
        ldy #1
        lda T0+1
        sta (PTR),y
        rts

; array Y goes up to A X, and across to T0 - 1 if that isn't 0
dim:    sta N0
        lda ARRS+1,y
        bne @twice
        cpx #$38
        bcs e_mem
        inc N0
        bne @a
        inx
@a:     lda N0
        sta COUNTS,y
        txa
        sta COUNTS+1,y
        lda T0
        ora T0+1
        beq @one
        txa                     ; two sizes: neither above 255
        ora T0+1
        bne e_range
        lda T0
        sta SIZES,y
        sta N3
        lda N0
        sta N2
        phy
        jsr mul8
        ply
        ldx N2
        stx N0
        tax
        cmp #$38
        bcs e_mem
@one:   asl N0
        txa
        rol a
        sta N0+1                ; bytes
        sec
        lda ATOP
        sbc N0
        sta ATOP
        sta ARRS,y
        sta PTR
        lda ATOP+1
        sbc N0+1
        bcc e_mem
        sta ATOP+1
        sta ARRS+1,y
        sta PTR+1
        sbc #3
        cmp HTOP+1
        bcc e_mem
        lda #0
        ldx N0+1                ; whole pages, then the rest
        beq @rest
        tay
@p:     sta (PTR),y
        iny
        bne @p
        inc PTR+1
        dex
        bne @p
@rest:  ldy N0
        beq @r
@q:     dey
        sta (PTR),y
        bne @q                  ; (the last one written was at 0 if Y is 0)
@r:     rts
@twice: jsr error
        .byte "THAT ARRAY IS THERE ALREADY", 0
e_mem:  jsr error
        .byte "OUT OF MEMORY", 0
e_names: jsr error
        .byte "TOO MANY NAMES", 0

poke:   sta PTR
        stx PTR+1
        lda T0
        sta (PTR)
        rts
sys:    sta PTR
        stx PTR+1
        jmp (PTR)

; ---- loops -------------------------------------------------------------------------------------------------------------------

; the loop of number X begins behind the call
for:    pla
        sta BODIES,x
        pla
        sta BODIES+1,x
        pha
        lda BODIES,x
        pha
        txa                     ; is it under way? Then it and what was in it are over
        ldy FSP
        beq @new
@s:     cmp LOOPS-1,y
        beq @is
        dey
        bne @s
        ldy FSP
        cpy #16
        bcs e_loops
@new:   iny
@is:    sta LOOPS-1,y
        sty FSP
        rts
e_loops: jsr error
        .byte "TOO MANY LOOPS", 0
e_next: jsr error
        .byte "NEXT WITHOUT FOR", 0
e_return: jsr error
        .byte "RETURN WITHOUT GOSUB", 0
e_deep: jsr error
        .byte "TOO MANY GOSUBS", 0

nextany: ldy FSP
        beq e_next
        ldx LOOPS-1,y
        bra around
next:   ldy FSP
        beq e_next
        txa
        cmp LOOPS-1,y
        beq around
@find:  dey                     ; the loops inside it are over
        beq e_next
        cmp LOOPS-1,y
        bne @find
        sty FSP
around: clc
        lda VARS,x
        adc STEPS,x
        sta VARS,x
        lda VARS+1,x
        adc STEPS+1,x
        sta VARS+1,x
        bvs @over
        lda STEPS+1,x
        bmi @down
        lda LIMS,x
        cmp VARS,x
        lda LIMS+1,x
        sbc VARS+1,x
@t:     bvc @n
        eor #$80
@n:     bmi @over
        pla
        pla
        lda BODIES+1,x
        pha
        lda BODIES,x
        pha
        rts
@down:  lda VARS,x
        cmp LIMS,x
        lda VARS+1,x
        sbc LIMS+1,x
        bra @t
@over:  dec FSP
        rts

; ---- DATA --------------------------------------------------------------------------------------------------------------------

; the next one: A is 255 before a number, a text's length before that
item:   lda DATAN
        bne @have
        ldy #L_NUM+1            ; the next line that has some
        lda (DATAL),y
        bmi @none
        ldy #L_DATA
        lda (DATAL),y
        sta DATAP
        iny
        lda (DATAL),y
        sta DATAP+1
        beq @no
        lda (DATAP)
        sta DATAN
        inc DATAP
        bne @no
        inc DATAP+1
@no:    ldy #1
        lda (DATAL),y
        tax
        lda (DATAL)
        sta DATAL
        stx DATAL+1
        bra item
@have:  dec DATAN
        lda (DATAP)
        rts
@none:  jsr error
        .byte "NO DATA LEFT", 0
; it has been read: A bytes and one
past:   sec
        adc DATAP
        sta DATAP
        bcc @r
        inc DATAP+1
@r:     rts

read:   jsr item
        cmp #255
        bne wrong
        ldy #2
        lda (DATAP),y
        pha
        dey
        lda (DATAP),y
        pha
        lda #2
        jsr past
        pla
        plx
        rts
readtext: jsr item
        cmp #255
        beq wrong
        ldy DATAP
        ldx DATAP+1
        jsr past
        tya
        rts
wrong:  jsr error
        .byte "OTHER KIND OF DATA", 0

; ---- texts -------------------------------------------------------------------------------------------------------------------

; S1 = the next buffer
temp:   lda SBUF
        clc
        adc #64
        and #$C0
        sta SBUF
        sta S1
        lda #>TEMPS
        sta S1+1
        rts

; the text that follows the call
literal: pla
        sta S0
        pla
        sta S0+1
        inc S0
        bne @m
        inc S0+1
@m:     lda (S0)
        clc
        adc S0
        tay
        lda S0+1
        adc #0
        pha
        phy
        lda S0
        ldx S0+1
        rts

; text A X is kept as text Y of A$ to Z$
strstore: sta S0
        stx S0+1
        lda strlocs,y
        sta S1
        lda strlocs+26,y
        sta S1+1
        lda (S0)
        cmp #STRLEN+1
        bcs e_long
        tay
@c:     lda (S0),y
        sta (S1),y
        dey
        bpl @c
        rts
e_long: jsr error
        .byte "TEXT TOO LONG", 0

; A X and then T0
strcat: sta S0
        stx S0+1
        sta S1
        stx S1+1
        cpx #>TEMPS             ; the last one made can be added to where it is
        bne @copy
        cmp SBUF
        beq @add
@copy:  jsr temp
        lda (S0)
        tay
@c:     lda (S0),y
        sta (S1),y
        dey
        bpl @c
@add:   lda (S1)
        clc
        adc (T0)
        cmp #64
        bcs e_long
        pha
        lda (S1)
        clc
        adc S1
        sta S0
        lda S1+1
        sta S0+1
        lda (T0)
        tay
        beq @z
@a:     lda (T0),y
        sta (S0),y
        dey
        bne @a
@z:     pla
        sta (S1)
made:   lda S1
        ldx S1+1
        rts

; A is below, at or above 0 as A X is before, the same as or after T0
strcmp: sta S0
        stx S0+1
        lda (S0)
        cmp (T0)
        bcc @m
        lda (T0)
@m:     tax
        beq @len
        ldy #1
@l:     lda (S0),y
        cmp (T0),y
        bne @d
        iny
        dex
        bne @l
@len:   lda (S0)
        cmp (T0)
        beq @same
@d:     bcc @less
        lda #1
        ldx #0
        rts
@less:  lda #$FF
        tax
        rts
@same:  lda #0
        tax
        rts

len:    sta S0
        stx S0+1
        lda (S0)
        ldx #0
        rts
asc:    sta S0
        stx S0+1
        ldx #0
        lda (S0)
        beq @r
        ldy #1
        lda (S0),y
@r:     rts
keytext: jsr getkey
        ora #0
        bne chr
        jsr temp
        lda #0
        sta (S1)
        bra made
chr:    pha
        jsr temp
        lda #1
        sta (S1)
        tay
        pla
        sta (S1),y
        bra made

; T0 as a number of letters
few:    lda T0+1
        bmi @none
        bne @all
        lda T0
        rts
@none:  lda #0
        rts
@all:   lda #$FF
        rts
left:   sta S0
        stx S0+1
        stz N2
        jsr few
        bra part
right:  sta S0
        stx S0+1
        jsr few
        sta N3
        lda (S0)
        sec
        sbc N3
        bcs @s
        lda #0
@s:     sta N2
        lda N3
; A letters of text S0, the first N2 left out
part:   sta N3
        lda (S0)
        sec
        sbc N2
        bcs @h
        lda #0
@h:     cmp N3
        bcc @m
        lda N3
@m:     pha
        jsr temp
        lda S0
        clc
        adc N2
        sta S0
        bcc @n
        inc S0+1
@n:     pla
        sta (S1)
        tay
        beq @z
@c:     lda (S0),y
        sta (S1),y
        dey
        bne @c
@z:     bra made
; the text and where to begin are on the stack, how many letters in A X
mid:    sta T0
        stx T0+1
        ply
        sty N0
        ply
        sty N0+1
        plx
        pla
        cpx #0
        beq @f
        lda #0
        cpx #$80
        bcs @f
        dec a
@f:     tax
        beq @one
        dec a
@one:   sta N2
        plx
        pla
        sta S0
        stx S0+1
        lda N0+1
        pha
        lda N0
        pha
        jsr few
        bra part

; a number as a text
str:    sta N0
        stx N0+1
        jsr temp
        ldy #1
        bit N0+1
        bpl @pos
        lda #'-'
        sta (S1),y
        iny
        sec
        lda #0
        sbc N0
        sta N0
        lda #0
        sbc N0+1
        sta N0+1
@pos:   sty N1
        ldx #6
        lda N0+1
        bne @w
        ldx #2
        lda N0
        cmp #10
        bcc @last
@w:     stz N1+1
@s:     lda N0
        cmp tens,x
        lda N0+1
        sbc tens+1,x
        bcc @d
        sta N0+1
        lda N0
        sbc tens,x
        sta N0
        inc N1+1
        bra @s
@d:     lda N1+1
        bne @e
        cpy N1
        beq @k
@e:     ora #'0'
        sta (S1),y
        iny
@k:     dex
        dex
        bpl @w
@last:  lda N0
        ora #'0'
        sta (S1),y
        tya
        sta (S1)
        jmp made
tens:   .word 10, 100, 1000, 10000

; the number that text A X begins with
val:    sta S0
        stx S0+1
        lda (S0)
        tay
        lda #0
        sta LINE,y
        tya
        beq valline
@c:     lda (S0),y
        sta LINE-1,y
        dey
        bne @c
; the number in LINE
valline: stz TI
        jsr peek
        cmp #'-'
        php
        bne @n
        inc TI
        jsr peek
@n:     jsr number
        lda EV
        ldx EV+1
        plp
        bne @r
        jmp negate
@r:     rts

; ---- when something is wrong ----------------------------------------------------------------------------------------------------

; the text that follows the call, and the line it happened in
error:  pla
        sta S0
        pla
        sta S0+1
        jsr where
        jsr fresh
        ldy #1
@l:     lda (S0),y
        beq @e
        jsr putw
        iny
        bra @l
@e:     jsr inline
        lda REFB
        sta REFS
        lda REFB+1
        sta REFS+1
        jmp ready

inline: lda LN+1
        bmi @r
        jsr say
        .byte " IN ", 0
        lda LN
        ldx LN+1
        jsr prnum
@r:     jmp newline

; ESC and BREAK pull the processor out of whatever it does
break:  pha
        lda RUNS
        bne @b
        pla
        rti
@b:     pla                     ; (only where it was is of interest)
        pla
        jsr where
        lda #0
        sta HELD
        sta SSET
        lda CPHASE              ; INPUT was waiting
        beq @c
        jsr settle
        jsr flip
@c:     jsr fresh
        jsr say
        .byte "STOPPED", 0
        jsr inline
        lda KEYT
        jmp ready

; LN = the line that runs: the first address on the stack that lies in one. $FFFF if there is none
where:  tsx
        inx
        inx
        lda RUNS
        bpl @not
        jsr @from               ; addresses lie in twos on the stack, unless it was stopped between two pushes
        bcc @r
        inx
        jsr @from
        bcc @r
@not:   lda #$FF
        sta LN
        sta LN+1
@r:     rts
@from:  phx
@l:     inx
        inx
        beq @none
        cpx #1
        beq @none
        lda $0100,x             ; the high byte
        cmp #>HEAP
        bcc @l
        cmp #>RAMEND
        bcs @l
        sta T0+1
        lda $00FF,x
        sta T0
        lda HEADB
        ldy HEADB+1
@n:     sta T1
        sty T1+1
        ldy #L_NUM+1
        lda (T1),y
        bmi @l
        ldy #L_CODE             ; from its code
        lda T0
        cmp (T1),y
        iny
        lda T0+1
        sbc (T1),y
        bcc @on
        ldy #L_JUMP             ; to the jump at its end
        lda (T1),y
        cmp T0
        iny
        lda (T1),y
        sbc T0+1
        bcs @is
@on:    ldy #1
        lda (T1),y
        tay
        lda (T1)
        bra @n
@is:    ldy #L_NUM
        lda (T1),y
        sta LN
        iny
        lda (T1),y
        sta LN+1
        plx
        clc
        rts
@none:  plx
        sec
        rts

; ---- the editor --------------------------------------------------------------------------------------------------------------------

; Reads a line into LINE. What is typed is kept on the screen alone. The cursor can go anywhere; RETURN takes the whole
; line it stands in.
edit:   jsr settle
        lda ROW
        sta CROW
        jsr flag
        stx SROW
        lda COL
        sta SCOL
        stz TYPED
        stz MOVED
        lda #3
        sta HELD
@show:  lda KEYT                ; the next key is there already: the cursor needn't show
        bmi @key
        jsr settle
        jsr flip
@wait:  wai
        lda #3
        jsr calls
        lda KEYT
        bmi @key
        lda BEAT
        and #7
        bne @wait
        bra @show
@key:   jsr caps
        pha
        lda BEAT                ; when keys are struck is chance
        adc SEED
        sta SEED
        ora SEED+1
        bne @s
        inc SEED
@s:     lda CPHASE
        beq @off
        jsr flip
@off:   pla
        ldx #7
@f:     cmp editkeys,x
        beq @do
        dex
        bpl @f
        cmp #32
        bcc @show
        ldx MOVED
        bne @in
        ldx TYPED
        cpx #MOSTIN
        bcs @show
        inc TYPED
        jsr putw
        bra @show
@in:    jsr insert
        bra @show
@do:    txa
        asl a
        tax
        jsr @go
        bra @show
@go:    jmp (editdo,x)
editkeys: .byte 13, 8, 27, 28, 29, 30, 31, 127
editdo: .word k_return, k_back, k_escape, k_up, k_down, k_left, k_right, k_delete

; the character under the cursor changes its colours with its ground
flip:   lda COL
        pha
        ora #$80
        sta COL
        lda INK
        asl a
        adc #$80
        rol a
        asl a
        adc #$80
        rol a
        sta INK
        lda CH
        sta CH
        lda CPHASE
        eor #1
        sta CPHASE
        pla
        sta COL
        lda INKV
        sta INK
        rts

k_escape: jsr k_end
        jsr newline
        pla                     ; (not back to where the key was looked up)
        pla
        jmp edit

k_up:   lda ROW
        beq moved
        dec a
        bra torow
k_down: lda ROW
        inc a
        cmp ROWS
        bcs moved
torow:  sta ROW
        sta CROW
moved:  lda #1
        sta MOVED
        rts
k_left: jsr moved
        lda COL
        beq @up
        dec a
        sta COL
        clc
        rts
@up:    lda ROW
        beq @no
        dec a
        sta ROW
        sta CROW
        lda COLS
        dec a
        sta COL
        clc
        rts
@no:    sec
        rts
k_right: jsr moved
        lda COL
        inc a
        cmp COLS
        bcs @down
        sta COL
        rts
@down:  lda ROW
        inc a
        cmp ROWS
        bcs @r
        sta ROW
        sta CROW
        stz COL
@r:     rts

k_back: lda MOVED
        bne @far
        lda TYPED
        beq @r
        dec TYPED
        lda COL
        beq @row
        lda #8
        sta CH
@r:     rts
@row:   jsr back                ; it was the last one of the row above
        ldx #$80
        jsr stay
        lda #32
        sta CH
        ldx #0
        bra stay
@far:   lda COL                 ; the place before this one, if it is of the same line
        bne @go
        jsr goeson
        beq @r
@go:    jsr k_left
k_delete: jsr moved
        lda COL
        pha
        lda ROW
        pha
@row2:  lda #15
        jsr command
        jsr below               ; does the line go on in the next row? Then its first one comes up
        beq @done
        stz COL
        lda CH
        pha
        jsr k_up
        lda COLS
        dec a
        ora #$80
        sta COL
        pla
        sta CH
        stz COL
        jsr k_down
        bra @row2
@done:  pla
        jsr torow
        pla
        sta COL
        rts

; one row up, to its end: this one no longer goes on from it
back:   jsr goeson
        stz WRAPS,x
        jmp k_left_quiet
k_left_quiet: jsr k_left
        stz MOVED
        rts
; bit 7 of X: the cursor stays where it is when something is written
stay:   stx N0
        lda COL
        and #$7F
        ora N0
        sta COL
        rts
; writes A and waits until that is done
command: sta CH
        jmp settle
; whether the cursor's row goes on from the one above (not 0)
goeson: lda ROW
        jsr flag
        lda WRAPS,x
        rts
; to the row below if the line goes on there (then not 0)
below:  lda ROW
        inc a
        cmp ROWS
        bcs @no
        pha
        jsr flag
        pla
        ldy WRAPS,x
        beq @r
        jsr torow
        lda #1
@r:     rts
@no:    lda #0
        rts

; makes room for A where the cursor is; what falls out of a row goes on in the next
insert: sta N2
        lda COL
        pha
        lda ROW
        pha
@e:     jsr below               ; is there room at the end of the line?
        bne @e
        lda COLS
        dec a
        sta COL
        lda CH
        cmp #33
        pla
        pha
        jsr torow
        pla
        plx
        stx COL
        bcs @full
        phx
        pha
@row:   lda COLS
        dec a
        ldx COL
        sta COL
        lda CH
        sta N3
        txa
        ora #$80
        sta COL
        lda #14
        jsr command
        lda N2
        sta CH
        lda N3
        sta N2
        stz COL
        jsr below
        bne @row
        pla
        jsr torow
        pla
        sta COL
        jmp k_right
@full:  rts

; the cursor to the last row of the line, its last column
k_end:  jsr below
        bne k_end
        rts

k_return: pla                   ; (to who called edit)
        pla
        stz HELD
        lda MOVED
        bne @moved
        ldx SROW                ; what was typed
        jsr unflag
        ldy TYPED
        sty N2
        lda SCOL
        bra @read
@moved: jsr goeson              ; the line the cursor is in, from its first row
        beq @first
        lda ROW
        dec a
        jsr torow
        bra @moved
@first: lda #MOSTIN
        sta N2
        lda #0
        cpx SROW
        bne @read
        lda SCOL
@read:  tax
        ldy #0
        lda N2
        beq @end
@l:     stx COL
        lda CH
        sta LINE,y
        iny
        dec N2
        beq @end
        inx
        cpx COLS
        bne @l
        phy
        jsr below
        php
        ldx #0
        plp
        beq @last
        ply
        bra @l
@last:  ply
@end:   lda MOVED               ; without the spaces at the end
        beq @z
@s:     cpy #0
        beq @z
        lda LINE-1,y
        cmp #32
        bne @z
        dey
        bra @s
@z:     lda #0
        sta LINE,y
        sty LINE-1
        jsr k_end
        jmp newline
; to the row whose place in WRAPS is X
unflag: txa
        sec
        sbc WTOP
        and #63
        jmp torow

; LINE in capitals but for what is in quotes
upper:  ldx #0
        ldy #0
@l:     lda LINE,x
        beq @r
        inx
        cmp #'"'
        bne @c
        tya
        eor #1
        tay
        bra @l
@c:     cpy #0
        bne @l
        cmp #'a'
        bcc @l
        cmp #'z'+1
        bcs @l
        and #$DF
        sta LINE-1,x
        bra @l
@r:     rts

; INPUT: a line, as a text
input:  jsr say
        .byte "? ", 0
        sei
        jsr edit
        jsr open
        lda LINE-1
        cmp #STRLEN+1
        bcc @r
        lda #STRLEN
        sta LINE-1
@r:     lda #<(LINE-1)
        ldx #>(LINE-1)
        rts

; ---- commands ----------------------------------------------------------------------------------------------------------------------

c_help: ldx #<help
        ldy #>help
        jsr tell
        jmp ready
; the text at X Y up to a 0
tell:   stx PTR
        sty PTR+1
@l:     lda (PTR)
        beq @r
        jsr putw
        inc PTR
        bne @l
        inc PTR+1
        bra @l
@r:     rts
help:   .byte "10 PRINT ", '"', "HI", '"', "  A LINE WITH A NUMBER IS KEPT", 13
        .byte "RUN  LIST 10-50  NEW  LOAD  SAVE  FREE", 13
        .byte "CTRL+C STOPS A PROGRAM", 13, 13
        .byte "PRINT INPUT IF THEN ELSE GOTO GOSUB RETURN", 13
        .byte "FOR TO STEP NEXT ON DIM DATA READ RESTORE", 13
        .byte "CLS AT COLOR PUT PLOT WAIT OUT POKE REM END", 13
        .byte "+ - * / MOD AND OR XOR NOT = < >", 13
        .byte "RND ABS SGN SQR SIN COS TIME KEY HELD IN", 13
        .byte "WIDTH HEIGHT CHAR PEEK LEN ASC VAL", 13
        .byte "CHR$ STR$ LEFT$ RIGHT$ MID$ KEY$", 13
        .byte "METER METER$ LINK STOCK STOCK$ ORDER SENT", 13
        .byte "STATION SEND HEARD$ FROM", 13
        .byte "SHARE ASK SHARED"
.if STORE
        .byte " KEEP KEPT$", 13
        .byte "SAVE ", '"', "NAME", '"', ",1  LOAD ", '"', "NAME", '"', ",1  FILES 1"
.endif
        .byte 13, 0

; LOAD name, or LOAD alone for the names there are; what isn't in here is looked for on the tape, and so is a name in quotes,
; which SAVE may have been given for another program than the one in here. A program in here is what
; the memory held once it had been typed in: its name, how long the rest is, then what images says
c_load:
.if STORE
        stz STARTIT
.endif
        jsr peek
        beq @names
        pha
        jsr filename
        pla
.if STORE
        jsr onstation
        bcs @store
.endif
        cmp #'"'
        beq @none
        ldx #<programs
        ldy #>programs
@l:     jsr image               ; the next one: its name
        beq @none
        ldx #0
        ldy #1
@c:     lda (S0),y
        cmp WORD,x
        bne @next
        iny
        inx
        txa
        cmp (S0)
        bne @c
        lda WORD,x
        beq @this
@next:  jsr after
        bra @l
@none:  jmp fromtape
.if STORE
@store: jmp fromstore
.endif
@names: ldx #<programs
        ldy #>programs
@p:     jsr image
        beq @end
        lda S0
        ldx S0+1
        jsr printtext
        jsr printtab
        lda PTR
        sta S0
        lda PTR+1
        sta S0+1
        jsr after
        bra @p
@end:   jsr say
        .byte "LOAD TAPE FOR ONE FROM A TAPE", 13, 0
        jmp ready
@this:  jsr loadit
        jmp ready
; the program image has found
loadit: jsr after               ; (PTR is where the rest begins)
        ldy #0
@h:     lda (PTR),y
        ldx heads,y
        sta $00,x
        iny
        cpy #headend-heads
        bne @h
        tya
        ldy PTR+1
        clc
        adc PTR
        bcc @k
        iny
@k:     sta S0
        sty S0+1
        lda #<(NAMES-1)         ; names, jumps, lines
        ldx #>(NAMES-1)
        jsr unpack
        lda #<(REFTAB-1)
        ldx #>(REFTAB-1)
        jsr unpack
        lda #<(HEAP-1)
        ldx #>(HEAP-1)
        jsr unpack
        lda REFS
        sta REFB
        lda REFS+1
        sta REFB+1
        lda #HEADB
        sta PREV
        stz PREV+1
        jmp clear
heads:  .byte NVAR, REFS, REFS+1, HTOP, HTOP+1, HEADB, HEADB+1, RUNJ+1, RUNJ+2
headend:
; What programs.py packed goes from S0 to behind A X. A byte n first: 0 is the end; up to 127 so many bytes follow; from 128 on
; the n - 126 bytes come again that stand as far back as the next byte says (0 is 256), from 192 on the n - 189 as far as the
; next two do. A point on the screen for each page.
unpack: sta S1
        stx S1+1
@next:  lda (S0)
        beq @end
        bmi @again
        ldy S0                  ; from right behind it
        sty PTR
        ldy S0+1
        sty PTR+1
        sta N0
        bra @skip
@again: cmp #192
        bcs @far
        sbc #125                ; (the carry is clear)
        sta N0
        ldy #1
        lda S1
        sec
        sbc (S0),y
        sta PTR
        lda S1+1
        sbc #0
        sta PTR+1
        lda (S0),y
        bne @one
        dec PTR+1
        bra @one
@far:   sbc #189
        sta N0
        ldy #1
        lda S1
        sec
        sbc (S0),y
        sta PTR
        iny
        lda S1+1
        sbc (S0),y
        sta PTR+1
        lda #2
        bra @skip
@one:   lda #1
@skip:  sec                     ; so many bytes of S0, and the first
        adc S0
        sta S0
        bcc @c
        inc S0+1
@c:     ldy N0
@l:     lda (PTR),y
        sta (S1),y
        dey
        bne @l
        lda N0
        clc
        adc S1
        sta S1
        bcc @next
        inc S1+1
        lda #'.'
        sta CH
        bra @next
@end:   inc S0
        bne @r
        inc S0+1
@r:     rts
; the program at X Y: S0 is its name, Z set if there is none any more
image:  stx S0
        sty S0+1
        stx PTR
        sty PTR+1
        lda (S0)
        rts
; past the name: PTR is where the rest begins, X Y where the next program does
after:  lda (S0)
        inc a
        clc
        adc S0
        sta S1
        lda S0+1
        adc #0
        sta S1+1
        lda S1
        clc
        adc #2
        sta PTR
        lda S1+1
        adc #0
        sta PTR+1
        ldy #1
        lda (S1)
        clc
        adc PTR
        tax
        lda (S1),y
        adc PTR+1
        tay
        rts

; ---- tapes -------------------------------------------------------------------------------------------------------------

; A program goes on tape as its text, so that a machine whose BASIC makes other code of it can read it as well: a while of
; ones, marks, the name, how long the text is, another while of ones, the lines (number, text, 0), and two sums over them.

tapemarks: .byte $AA, $56, $65
LEADER  = 40            ; sixteenths of a second
GAP     = 24

; the name at TI, in quotes or not, goes to WORD
filename: jsr peek
        cmp #'"'
        bne @n
        inc TI
@n:     ldx #8
@z:     stz WORD,x
        dex
        bpl @z
        ldx TI
        ldy #0
@l:     lda LINE,x
        beq @r
        cmp #'"'
        beq @r
        cmp #','
        beq @r
        cmp #'a'
        bcc @k
        cmp #'z'+1
        bcs @k
        eor #$20
@k:     sta WORD,y
        inx
        iny
        cpy #8
        bne @l
@r:     rts

; is there a serial port? It says back what is written there
hastape: lda #1
        jsr @is
        lda #2
        jsr @is
        lda #0
@is:    sta SSET
        eor SSET
        and #3
        bne @no
        rts
@no:    jsr say
        .byte "THERE IS NO TAPE CARD", 13, 0
        jmp ready

c_save: jsr filename
.if STORE
        jsr onstation
        ror TOSTORE
        bmi @to
.endif
        jsr hastape
@to:
        inc RUNS                ; (so that it can be stopped)
        lda WORD
        bne @named
        ldx #7
@d:     lda @unnamed,x
        sta WORD,x
        dex
        bpl @d
@named: jsr @first              ; how long is it all?
        stz N0
        stz N0+1
@size:  jsr @more
        beq @sized
        ldy #L_TEXT
@c:     lda (S0),y
        beq @z
        iny
        bra @c
@z:     tya
        sec
        sbc #L_TEXT-3
        clc
        adc N0
        sta N0
        bcc @k
        inc N0+1
@k:     jsr @next
        bra @size
@unnamed: .byte "PROGRAM", 0
@sized: lda N0
        ora N0+1
        bne @some
        jsr say
        .byte "THERE IS NO PROGRAM", 13, 0
        jmp ready
@some:
.if STORE
        bit TOSTORE
        bpl @tape
        stz NPIECE
        lda #16
        sta NPOS
        jsr @body
        lda #1
        jmp lastpiece
.endif
@tape:  jsr say
        .byte "PRESS RECORD, THEN RETURN", 13, 0
        lda N0                  ; (waiting uses N0)
        pha
        lda N0+1
        pha
        jsr waitkey
        lda KEYT
        jsr say
        .byte "SAVING ", 0
        ldx #0
@w:     lda WORD,x
        beq @e
        jsr putw
        inx
        cpx #8
        bne @w
@e:     jsr newline
        lda #2
        sta SSET
        lda #LEADER
        jsr waitfor
        ldx #0
@m:     lda tapemarks,x
        jsr send
        inx
        cpx #3
        bne @m
        ldx #0
@n:     lda WORD,x
        jsr send
        inx
        cpx #8
        bne @n
        plx
        pla
        jsr send
        txa
        jsr send
        lda #GAP
        jsr waitfor
        stz SUM
        stz SUM+1
        jsr @body
        lda SUM
        jsr send
        lda SUM+1
        jsr send
        bra @all
@body:  jsr @first
@line:  jsr @more
        beq @r
        ldy #L_NUM
        lda (S0),y
        jsr sendsum
        iny
        lda (S0),y
        jsr sendsum
        ldy #L_TEXT
@t:     lda (S0),y
        jsr sendsum
        iny
        cmp #0
        bne @t
        jsr @next
        bra @line
@r:     rts
@all:   lda SSET
        and #$20
        beq @all
        lda #8
        jsr waitfor
        stz SSET
        jsr fresh
        jsr say
        .byte "SAVED. PRESS STOP", 13, 0
        jmp ready
@first: lda HEADB
        ldx HEADB+1
        bra @at
; Z if S0 is past the last line
@more:  ldy #L_NUM+1
        lda (S0),y
        inc a
        rts
@next:  ldy #1
        lda (S0),y
        tax
        lda (S0)
@at:    sta S0
        stx S0+1
        rts

; sends A, and counts it in the sums
sendsum: pha
        clc
        adc SUM
        sta SUM
        clc
        adc SUM+1
        sta SUM+1
        jsr dot
        pla
send:
.if STORE
        bit TOSTORE
        bmi @s
.endif
@t:     bit SSET
        bvc @t
        sta SDATA
        rts
.if STORE
@s:     jmp piecemeal
.endif

; one for every 64 letters: a program takes half a minute, and is to be seen to get on
dot:    inc N0
        lda N0
        and #63
        bne @r
        lda #'.'
        jmp putw
@r:     rts

waitfor: ldx #0
        jmp wait

; sleeps for a sixteenth of a second. Z if there is nothing on the wire from the tape
nap:    lda #1
        jsr waitfor
        lda SSET
        and #8
        rts

; the next byte from the tape, or C if there is nothing on the wire
receive: lda SSET
        bmi @got
        and #8
        bne receive
        sec
        rts
@got:   lda SDATA
        clc
        rts
; the next of a program's, which ends in an error if there is none
letter: jsr receive
        bcs @no
        rts
@no:    pla
        pla
        jmp badtape

fromtape: jsr hastape
        inc RUNS
        jsr say
        .byte "PRESS PLAY ON THE TAPE", 13, 0
        lda #1
        sta SSET
@play:  jsr nap
        beq @play
        jsr say
        .byte "LISTENING", 13, 0
@hunt:  jsr receive             ; the marks
        bcs @quiet
@m1:    cmp tapemarks
        bne @hunt
        jsr receive
        bcs @quiet
        cmp tapemarks+1
        bne @m1
        jsr receive
        bcs @quiet
        cmp tapemarks+2
        bne @m1
        ldx #0
        stz T0                  ; is it another one's name?
@n:     jsr letter
        sta TEMPS,x
        eor WORD,x
        ora T0
        sta T0
        inx
        cpx #8
        bne @n
        jsr letter
        sta N0
        jsr letter
        sta N0+1
        ldx #4                  ; TAPE is whatever comes
@a:     lda WORD,x
        cmp @tape,x
        bne @o
        dex
        bpl @a
        stz T0
@o:     jsr say
        .byte "FOUND ", 0
        ldx #0
@p:     lda TEMPS,x
        beq @q
        jsr putw
        inx
        cpx #8
        bne @p
@q:     jsr newline
        lda T0
        beq @mine
        jmp @hunt
@quiet: ldy #160                ; ten seconds of nothing: that was all
@still: jsr nap
        bne @hunt
        dey
        bne @still
        stz SSET
        jsr say
        .byte "NOT FOUND ON THE TAPE", 13, 0
        jmp ready
@mine:  jsr roomfor
        jsr say
        .byte "READING", 0
        bra readtape
@tape:  .byte "TAPE", 0
; the text of a program, of N0 bytes, goes to the end of the memory. S1 is where
roomfor: jsr new
        sec
        lda #<RAMEND
        sbc N0
        sta S1
        sta TAPE
        sta ATOP
        lda #>RAMEND
        sbc N0+1
        sta S1+1
        sta TAPE+1
        sta ATOP+1
        cmp #>HEAP+3
        bcs @r
        stz SSET
        jmp e_mem
@r:     rts
readtape: stz SUM
        stz SUM+1
@b:     lda SSET                ; (some 70 cycles a byte, of 156)
        bmi @got
        and #8
        bne @b
        jmp badtape
@got:   lda SDATA
        sta (S1)
        clc
        adc SUM
        sta SUM
        clc
        adc SUM+1
        sta SUM+1
        jsr dot
        inc S1
        bne @b
        inc S1+1
        ldx S1+1
        cpx #>RAMEND
        bne @b
        jsr letter
        cmp SUM
        bne badtape
        jsr letter
        cmp SUM+1
        bne badtape
        stz SSET
        jsr fresh
fromtext: jsr say
        .byte "LOADING", 0
@line:  lda TAPE+1              ; line by line it becomes a program
        cmp #>RAMEND
        beq @done
        lda #'.'
        jsr putw
        jsr @take
        sta LN
        jsr @take
        sta LN+1
        ldx #0
@t:     jsr @take
        sta LINE,x
        inx
        cmp #0
        bne @t
        stz TI
        lda TAPE
        sta ATOP
        lda TAPE+1
        sta ATOP+1
        jsr enter
        bra @line
@done:  jsr clear
        jsr newline
.if STORE
        lda STARTIT
        beq @r2
        jmp c_run
@r2:
.endif
        jmp ready
@take:  lda (TAPE)
        inc TAPE
        bne @r
        inc TAPE+1
@r:     ora #0
        rts
badtape: stz SSET
        jsr new
        jsr fresh
        jsr say
        .byte "TAPE ERROR. TRY AGAIN", 13, 0
        jmp ready
