; ---- the cable ---------------------------------------------------------------------------------------------------------------
;
; The chip of the network port (net.v) does the talking: it sends what is on its pages 4 to 7, takes in what is for this station on
; pages 0 to 3, one after another, and gives others its page 12 when they ask for it, so SHARE costs whoever asks some time and this
; computer none. Messages go to MAIL, as those from the radio do. What is asked of a store is in store.s.

ONEPAGE = $40           ; for NWHAT: one page, four, and somebody's page 12
FOURS   = $60
THEIRS  = $8C

; is there a network port?
cable:  stz NCARD
        lda #31
        sta NPAGE
        sta NET+THERE
        cmp NET+THERE
        bne p_n
        inc NCARD
        stz NTO
        stz NFREE
        lda #1
        sta NSTORE
        lda #8                  ; nothing has been shared yet
        jsr @z
        lda #12
@z:     sta NPAGE
        ldx #63
@l:     stz NET,x
        dex
        bpl @l
p_n:    rts
e_nonet: jmp e_net
e_range6: jmp e_range

; what has come goes to MAIL, if there is room there; else it stays where it is
intake: lda NCARD
        beq p_n
@a:     bit NTO
        bpl p_n
        php
        sei                     ; (a radio puts things there as well)
        stz NPAGE
        lda NET
        bne @drop               ; an answer nobody waits for any more
        lda RTAIL
        inc a
        and #7
        cmp RHEAD
        beq @full
        pha
        lda NET+1
        and #15
        tax
        lda NET+2
        cmp LASTS,x
        beq @same               ; it has been here before
        sta LASTS,x
        lda RTAIL
        jsr where64
        sta S0
        stx S0+1
        ldy #STRLEN+4
@c:     lda NET,y
        sta (S0),y
        dey
        bpl @c
        pla
        sta RTAIL
        bra @drop
@same:  pla
@drop:  stz NFREE
        plp
        bra @a
@full:  plp
        rts

; how a page that is sent begins: what sort of thing it is (A), whom from, its number
head:   ldx #4
        stx NPAGE
        sta NET
        lda NWHAT
        sta NET+1
        lda RNEXT
        sta NET+2
        rts

; sends A to RDEST. SENT says whether it got there, and so does Z, being clear. Whoever finds the other busy, or sends at the same time as
; another, tries again after a while that isn't the same for all
over_:  sta NKIND
        lda #6
        sta NTRY
        stz SENT
        stz SENT+1
@t:     lda RDEST
        sta NTO
        lda NKIND
        sta NWHAT
@w:     jsr intake
        bit NTO
        bvs @w
        lda NTO
        and #$20
        bne @ok
        dec NTRY
        beq @r
        lda NWHAT
        adc BEAT
        and #7
        inc a
        inc a
        jsr beats
        bra @t
@ok:    inc SENT
@r:     lda SENT
        rts

; SHARE which, value: others can ask for it from now on
share:  dec a
        cmp #32
        bcs e_range6
        ldy NCARD
        beq e_nonet
        asl a
        tay
        lda #12
        sta NPAGE
        lda T0
        sta NET,y
        lda T0+1
        sta NET+1,y
        rts
; ASK station: all 32 that it shares come over
askfrom: sta RDEST
        lda NCARD
        beq e_nonet
        lda #THEIRS
        jmp over_
; the one asked for last, number A
shared: dec a
        cmp #32
        bcs e_range6
        ldy NCARD
        beq e_nonet
        asl a
        tay
        lda #8
        sta NPAGE
        ldx NET+1,y
        lda NET,y
        rts

.if NOSTORE
lineno = e_net
putline = e_net
kept   = e_net
c_files = syntax
c_kill = syntax
.endif
.if STORE
; ---- a store -----------------------------------------------------------------------------------------------------------------

; request A, about WORD and NPIECE, on the page to be sent
request: pha
        lda NCARD
        beq e_nonet
        jsr nextnum
        lda #1
        jsr head
        pla
        sta NET+3
        ldx #7
@n:     lda WORD,x
        sta NET+5,x
        dex
        bpl @n
        lda NPIECE
        sta NET+13
        stz NET+14
        lda NSTORE
        sta RDEST
        rts
; the same, and it is sent, and waited for what the store says. A is how it went: 0 for well, 255 if nobody answers. The answer
; stays on page 0 until NFREE
asks:   jsr request
asked:  lda #ONEPAGE
        jsr over_
        beq silent
        bra reply
silent: lda #255
        rts
reply:  lda #192                ; twelve seconds: its drum may turn slowly
        sta NTRY
@l:     bit NTO
        bmi @come
        lda #1
        jsr waitfor
        dec NTRY
        bne @l
        bra silent
@come:  stz NPAGE
        lda NET
        cmp #2
        bne @other
        lda NET+2
        cmp RNEXT
        bne @other
        lda NET+3
        rts
@other: jsr intake
        bit NTO
        bpl @l
        lda RHEAD               ; there is no more room, and what this waits for can't come: the oldest one goes
        inc a
        and #7
        sta RHEAD
        bra @other

; KEEP which, text, and KEPT$(which)
lineno: dec a
        cmp #96
        bcs e_range6
        sta NPIECE
        rts
putline: pha
        phx
        lda #5
        jsr request
        plx
        pla
        sta S0
        stx S0+1
        lda (S0)
        cmp #STRLEN+1
        bcs e_long2
        tay
@c:     lda (S0),y
        sta NET+16,y
        dey
        bpl @c
        jsr asked
        beq @r
        stz SENT
@r:     stz NFREE
        rts
e_long2: jmp e_long
kept:   jsr lineno
        jsr temp
        lda #0
        sta (S1)
        lda #6
        jsr asks
        beq @ok
        stz SENT
        bra @r
@ok:    ldy NET+16
@c:     lda NET+16,y
        sta (S1),y
        dey
        bpl @c
@r:     stz NFREE
        jmp made

; is there a comma, and a station's number behind it? Then C is set, and that is the store
onstation: pha
        ldx TI
@l:     lda LINE,x
        beq @no
        inx
        cmp #','
        bne @l
        stx TI
        jsr number
        lda EV
        sta NSTORE
        jsr ours
        pla
        sec
        rts
@no:    pla
        clc
        rts

; the name * stands for the program this station starts with, if it is a terminal: DESK and its number
ours:   lda WORD
        cmp #'*'
        bne @r
        ldx #3
@c:     lda desk,x
        sta WORD,x
        dex
        bpl @c
        lda NWHAT
        ldy #'0'-1
        sec
@t:     iny
        sbc #10
        bcs @t
        adc #'0'+10
        cpy #'0'
        beq @one
        sty WORD+4
        inx
@one:   sta WORD+5,x
        stz WORD+6,x
@r:     rts
desk:   .byte "DESK"
; a terminal has just been switched on: it runs that program, as soon as there is a store that has it
terminal: inc RUNS
        lda NCARD
        bne @a
@no:    jmp ready
@a:     jsr say
        .byte "WAITING FOR THE STORE", 13, 0
        ldx #7
@z:     stz WORD,x
        dex
        bne @z
        lda #'*'
        sta WORD
        jsr ours
@l:     lda #200                ; (there is never such a piece: is there the program?)
        sta NPIECE
        lda #1
        sta STARTIT
        jsr asks
        stz NFREE
        cmp #2
        beq fromstore
        cmp #1
        beq why
        lda #16
        jsr waitfor
        bra @l

; what went wrong
why:    stz NFREE
        pha
        jsr newline
        pla
        ldx #<@none
        ldy #>@none
        cmp #1
        beq @say
        ldx #<@still
        ldy #>@still
        cmp #3
        beq @say
        ldx #<@isfull
        ldy #>@isfull
        cmp #4
        beq @say
        ldx #<@nobody
        ldy #>@nobody
@say:   jsr tell
        jmp ready
@none:  .byte "THERE IS NO SUCH FILE", 13, 0
@still: .byte "ITS DRUM STANDS STILL", 13, 0
@isfull: .byte "ITS DRUM IS FULL", 13, 0
@nobody: .byte "NO ANSWER. TRY AGAIN", 13, 0

; LOAD from a store
fromstore: inc RUNS             ; (so that it can be stopped)
        stz NPIECE
@p:     lda #1
        jsr asks
        bne why
        lda NPIECE
        bne @on
        lda NET+5
        sta N0
        lda NET+6
        sta N0+1
        jsr roomfor
        stz NPAGE
@on:    ldx NET+4
        ldy #16
        stz NPOS
@c:     lda NET,y
        sta (S1)
        inc S1
        bne @k
        inc S1+1
@k:     iny
        cpy #64
        bne @n
        ldy #0
        inc NPOS
        lda NPOS
        sta NPAGE
@n:     dex
        bne @c
        stz NFREE
        lda #'.'
        jsr putw
        inc NPIECE
        lda S1+1
        cmp #>RAMEND
        bne @p
        jsr newline
        jmp fromtext

; SAVE to one: byte A of the text goes on the pages, and those are sent when they are full
piecemeal: sta NBYTE
        phx
        lda NPOS
        bne @k
        phy
        jsr piece               ; (A is 0: not the last)
        ply
        lda #'.'
        jsr putw
@k:     lda NPOS
        rol a
        rol a
        rol a
        and #3
        ora #4
        sta NPAGE
        lda NPOS
        inc NPOS
        and #63
        tax
        lda NBYTE
        sta NET,x
        plx
        rts
piece:  pha
        lda #2
        jsr request
        pla
        sta NET+14
        lda NPOS
        sec
        sbc #16
        sta NET+4
        lda #FOURS
        jsr over_
        beq @no
        inc NPIECE
        lda #16
        sta NPOS
        rts
@no:    lda #255
        jmp why
lastpiece: jsr piece
        jsr reply
        bne why2
saved:  stz NFREE
        jsr newline
        jsr say
        .byte "DONE", 13, 0
        jmp ready
why2:   jmp why

; KILL name: a store forgets it
c_kill: jsr filename
        jsr onstation
        lda #4
        jsr asks
        bne why2
        bra saved

; FILES station: the names there are, how many bytes each has, and whom it is from
c_files: inc RUNS
        jsr peek
        beq @go
        jsr number
        lda EV
        sta NSTORE
@go:    stz NPIECE
@p:     lda #3
        jsr asks
        bne why2
        lda NET+5
        sta NPIECE
        lda NET+4
        sta NHOW
        lda #16
        sta NPOS
@f:     lda NHOW
        beq @end
        sec
        sbc #16
        sta NHOW
        lda NPOS
        rol a
        rol a
        rol a
        and #3
        sta NPAGE
        lda NPOS
        and #63
        tay
        ldx #8
@n:     lda NET,y
        bne @c
        lda #' '
@c:     jsr putw
        iny
        dex
        bne @n
        lda #' '
        jsr putw
        phy
        lda NET+5,y
        tax
        lda NET+4,y
        jsr prnum
        jsr say
        .byte " BYTES FROM ", 0
        ply
        lda NET+3,y
        ldx #0
        jsr prnum
        jsr newline
        clc
        lda NPOS
        adc #16
        sta NPOS
        bra @f
@end:   stz NFREE
        lda NPIECE
        bne @p
        jmp ready
.endif
