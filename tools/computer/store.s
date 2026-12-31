; The program of a store: a Voltaic-65 without a keyboard and with a network port and a magnetic drum on its bus. It keeps programs,
; and lines of text, for all the computers on the cable.
;
; Whoever wants something sends a page, or four, and is answered by one or four. They begin with 16 bytes:
;
;   0  1 for a request, 2 for an answer (0 is a message from BASIC, which isn't for here)
;   1  whom it is from          2  a number, which the answer has as well
;   3  what is wanted; in an answer how it went, 0 for well
;   4  how many bytes there are 5  eight letters of a name; in an answer how long the whole file is, or where to go on
;   13 which piece, or line     14 whether it is the last one
;
; and 48 or 240 more. A piece of a file is what stands in such a frame, so the drum has the frames as they came.

NET     = $9B00         ; the network port (net.v): 64 bytes of the page last written to NPAGE
NPAGE   = $9B40
NTO     = $9B80         ; whom to send to, and 128 to have the processor woken; read, 7 one came, 6 one goes, 5 it got there
NWHAT   = $9B81         ; sends; read, this one's number
NFREE   = $9B82
ONE     = $40           ; for NWHAT: a page, four pages
FOUR    = $60
DRUM    = $9C00         ; the drum: 1 reads and 2 writes, the sector, how many; then how it went
DPAGE   = $9C40
CH      = $8000         ; a screen, if there is one
COL     = $8001
INK     = $8003
THERE   = $3F

RQ      = $00           ; the first bytes of the request
FROM    = $01
SEQ     = $02
WHAT    = $03
COUNT   = $04
NAME    = $05
WHICH   = $0D
FINAL   = $0E
HOW     = $10           ; the answer's
SIZE    = $11
PTR     = $13           ; an entry of the directory
ENTRY   = $15           ; which that is
BLOCK   = $16
HELDB   = $17           ; the block that is in the drum's pages, or 0
SLOT    = $18
SCREEN  = $19
T0      = $1A
T1      = $1B
TRY     = $1C
NEXT    = $1D
N0      = $1E
TXT     = $20

DIR     = $0200         ; 32 files of 16 bytes: name, first block, how many, bytes in the last, whom from, how long, 0 0
FAT     = $0400         ; for each block the next, or 1 if it is the last, or 0 if it is free, or 2 if it isn't for files
SFROM   = $0480         ; files on their way in, by place: whom from (0 for none), first block, last, how many, bytes in that, how it went
SFIRST  = $0488
SLAST   = $0490
SMANY   = $0498
SBYTES  = $04A0
SHOW    = $04A8
PLACES  = 8

BLOCKS  = 104           ; of four sectors; the first three are the directory's and FAT's, and from here on there are the lines
LINES   = 96
FATS    = 8             ; the sector FAT is in
LINE0   = 416

OK      = 0
UNKNOWN = 1
PAST    = 2
STILL   = 3
FULL    = 4
MIXED   = 5

        .org $A000
reset:  sei
        cld
        ldx #$FF
        txs
        stz HELDB
        ldx #PLACES-1
@s:     stz SFROM,x
        dex
        bpl @s
        jsr seek
        stz NTO
        stz NFREE
        jsr say
        .byte 12, "STORE ", 0
        lda NWHAT
        jsr number
        jsr newline
        jsr mount
        jsr free
        jsr say
        .byte " BLOCKS FREE", 13, 0

; ---- one request after another -----------------------------------------------------------------------------------------

loop:   lda #$80
        sta NTO
@w:     bit NTO
        bmi @come
        wai                     ; (it is only here to be woken; nothing has to be done for that)
        bra @w
@come:  jsr take
        bcs @no
        lda WHAT
        asl a
        tax
        jsr @do
        bra loop
@do:    jmp (does-2,x)
@no:    stz NFREE
        bra loop
; the first bytes of what came. C if it is nothing for a store
take:   stz NPAGE
        ldy #15
@h:     lda NET,y
        sta RQ,y
        dey
        bpl @h
        lda RQ
        cmp #1
        bne @no
        lda WHAT
        beq @no
        cmp #7
        rts
@no:    sec
        rts
does:   .word read, write, list, delete, keep, kept

; a piece of a file
read:   stz NFREE
        jsr find
        bcs @un
        lda WHICH
        bne @q
        jsr log
        .byte "LOADS ", 0
@q:     ldy #9
        lda WHICH
        cmp (PTR),y
        bcs @past
        ldy #8                  ; so many blocks on from the first
        ldx WHICH
        lda (PTR),y
@n:     dex
        bmi @at
        tay
        lda FAT,y
        bra @n
@at:    sta BLOCK
        jsr fetch
        bne failed
        lda #240
        ldx BLOCK
        ldy FAT,x
        sty NEXT
        cpy #1
        bne @all
        ldy #10
        lda (PTR),y
@all:   sta COUNT
        ldy #12
        lda (PTR),y
        sta SIZE
        iny
        lda (PTR),y
        sta SIZE+1
        jsr across
        stz HOW
        lda #FOUR
        jsr answer
        lda NEXT                ; it will want the next one: that can come round meanwhile
        cmp #1
        beq @r
        sta BLOCK
        jmp start
@r:     rts
@un:    lda #UNKNOWN
        .byte $2C
@past:  lda #PAST
failed: sta HOW
        stz COUNT
        lda #ONE
        jmp answer

; the next piece of a file, that goes into the directory once it is whole
write:  jsr place
        lda WHICH
        bne @on
        jsr log
        .byte "SAVES ", 0
        ldx SLOT
        jsr drop
        lda FROM
        sta SFROM,x
        stz SMANY,x
        stz SHOW,x
        lda WHICH
@on:    ldy SHOW,x              ; (it went wrong before: that is what the last piece is told)
        bne @twice
        cmp SMANY,x
        beq @new
        inc a
        cmp SMANY,x
        beq @twice              ; (it has that already, but the sender wasn't told)
        lda #MIXED
        bra @bad
@new:   ldy #3                  ; a free block
@f:     lda FAT,y
        beq @have
        iny
        cpy #BLOCKS
        bne @f
        lda #FULL
@bad:   ldx SLOT
        sta SHOW,x
@twice: stz NFREE
        bra @end
@have:  lda #1
        sta FAT,y
        sty BLOCK
        lda SMANY,x
        bne @link
        tya
        sta SFIRST,x
        bra @l
@link:  tya
        ldy SLAST,x
        sta FAT,y
@l:     lda BLOCK
        sta SLAST,x
        inc SMANY,x
        lda COUNT
        sta SBYTES,x
        jsr ready
        stz HELDB
        jsr back
        stz NFREE               ; from here on the next one may come
        lda #2
        jsr go
        jsr ready
        bne @bad
@end:   lda FINAL
        beq @r
        ldx SLOT
        lda SHOW,x
        bne @lost
        jsr find                ; one of that name makes way for it
        bcs @first
        jsr unchain
        bra @put
@first: jsr vacant
        bcc @put
        ldx SLOT
        lda #FULL
@lost:  pha
        jsr drop
        pla
        jmp failed
@put:   ldy #7
@c:     lda NAME,y
        sta (PTR),y
        dey
        bpl @c
        ldx SLOT
        ldy #8
        lda SFIRST,x
        sta (PTR),y
        iny
        lda SMANY,x
        sta (PTR),y
        iny
        lda SBYTES,x
        sta (PTR),y
        iny
        lda FROM
        sta (PTR),y
        stz SIZE+1              ; 240 for each but the last
        lda SBYTES,x
        sta SIZE
        ldy SMANY,x
@m:     dey
        beq @sized
        lda SIZE
        clc
        adc #240
        sta SIZE
        bcc @m
        inc SIZE+1
        bra @m
@sized: ldy #12
        lda SIZE
        sta (PTR),y
        iny
        lda SIZE+1
        sta (PTR),y
        stz SFROM,x
        jsr keepall
        jmp failed              ; (or not: that is in A)
@r:     rts

; whose file is this? SLOT is its place, and so is X. C if there is no such place
place:  ldx #PLACES-1
@l:     lda SFROM,x
        cmp FROM
        beq @is
        dex
        bpl @l
        ldx #PLACES-1           ; a new one, or that of one who never came to an end
@e:     lda SFROM,x
        beq @is
        dex
        bpl @e
        lda FROM
        and #PLACES-1
        tax
@is:    stx SLOT
        lda SFROM,x
        cmp FROM
        beq @r
        pha
        pla
        beq @z
        jsr drop
@z:     ldx SLOT
        stz SMANY,x             ; (so a piece from the middle of one isn't taken)
@r:     rts
; forgets the file on its way into place SLOT, which is X
drop:   ldx SLOT
        lda SFROM,x
        beq @r
        stz SFROM,x
        lda SMANY,x
        beq @r
        lda SFIRST,x
        jsr chain
        ldx SLOT
@r:     rts
; frees the blocks of the file at PTR, or from A on
unchain: ldy #8
        lda (PTR),y
chain:  tay
@l:     ldx FAT,y
        lda #0
        sta FAT,y
        txa
        tay
        cpy #3
        bcs @l
        rts

; the names there are, from place WHICH on: 15 of them, and where the next is, or 0
list:   stz NFREE
        lda WHICH
        sta ENTRY
        stz COUNT
        stz SIZE
        stz SIZE+1
        lda #4
        sta T1                  ; the page, and where in it
        sta NPAGE
        ldx #16
@e:     lda ENTRY
        cmp #32
        beq @sent
        jsr entry
        lda (PTR)
        beq @next
        ldy #0
@c:     lda (PTR),y
        sta NET,x
        inx
        iny
        cpy #16
        bne @c
        clc
        lda COUNT
        adc #16
        sta COUNT
        cpx #64
        bne @next
        ldx #0
        inc T1
        lda T1
        cmp #8
        beq @full
        sta NPAGE
@next:  inc ENTRY
        bra @e
@full:  lda ENTRY
        inc a
        and #31
        sta SIZE
@sent:  stz HOW
        lda #FOUR
        jmp answer

delete: stz NFREE
        jsr find
        bcs @un
        jsr log
        .byte "DELETES ", 0
        jsr unchain
        lda #0
        sta (PTR)
        jsr keepall
        jmp failed
@un:    lda #UNKNOWN
        jmp failed

; a line of text comes in a page, and is kept as that
keep:   jsr line
        bcs @no
        lda #4
        sta DPAGE
        stz NPAGE
        ldy #63
@c:     lda NET,y
        sta DRUM,y
        dey
        bpl @c
        stz NFREE
        lda #2
        jsr goline
        jsr ready
        jmp failed
@no:    stz NFREE
        lda #PAST
        jmp failed
kept:   stz NFREE
        jsr line
        bcs @no
        lda #1
        jsr goline
        jsr ready
        bne @f
        lda #4
        sta DPAGE
        sta NPAGE
        ldy #63
@c:     lda DRUM,y
        sta NET,y
        dey
        bpl @c
        lda DRUM                ; nothing was ever kept there: as good as an empty one
        bne @k
        stz NET+16
@k:     lda #0
        .byte $2C
@no:    lda #PAST
@f:     jmp failed
; is there a line WHICH? The drum is free then, and its pages too
line:   lda WHICH
        cmp #LINES
        bcs @r
        jsr ready
        stz HELDB
        clc
@r:     rts
goline: pha
        stz DPAGE
        clc
        lda WHICH
        adc #<LINE0
        sta DRUM+1
        lda #>LINE0
        adc #0
        sta DRUM+2
        lda #1
        bra gone

; ---- the directory -----------------------------------------------------------------------------------------------------

; the file NAME: PTR is where its entry is, ENTRY which. C if there is none
find:   stz ENTRY
@l:     jsr entry
        ldy #7
@c:     lda (PTR),y
        cmp NAME,y
        bne @n
        dey
        bpl @c
        lda NAME
        beq @no
        clc
        rts
@n:     inc ENTRY
        lda ENTRY
        cmp #32
        bne @l
@no:    sec
        rts
vacant: stz ENTRY
@l:     jsr entry
        lda (PTR)
        beq @is
        inc ENTRY
        lda ENTRY
        cmp #32
        bne @l
        sec
        rts
@is:    clc
        rts
entry:  lda ENTRY
        asl a
        asl a
        asl a
        asl a
        sta PTR
        lda #>DIR
        adc #0
        sta PTR+1
        rts

; FAT and the directory's sector with ENTRY go to the drum. A is how that went
keepall: jsr ready
        stz HELDB
        lda #4
        sta DPAGE
        ldy #63
@a:     lda FAT,y
        sta DRUM,y
        dey
        bpl @a
        lda #5
        sta DPAGE
        ldy #63
@b:     lda FAT+64,y
        sta DRUM,y
        dey
        bpl @b
        lda #6
        sta DPAGE
        ldy #3
@m:     lda magic,y
        sta DRUM,y
        dey
        bpl @m
        stz DPAGE
        lda #FATS
        sta DRUM+1
        stz DRUM+2
        lda #3
        sta DRUM+3
        lda #2
        sta DRUM
        jsr ready
        bne @r
        lda ENTRY
        and #$FC
        sta T0                  ; four to a sector
        asl a
        asl a
        asl a
        asl a
        sta PTR
        lda #>DIR
        adc #0
        sta PTR+1
        lda #4
        sta DPAGE
        ldy #63
@c:     lda (PTR),y
        sta DRUM,y
        dey
        bpl @c
        stz DPAGE
        lda T0
        lsr a
        lsr a
        sta DRUM+1
        stz DRUM+2
        lda #1
        sta DRUM+3
        inc a
        sta DRUM
        jsr ready
@r:     rts
magic:  .byte "V65D"

; what is on the drum? It waits until there is one that turns, and says so. A new one gets an empty directory
mount:  ldx #0
@w:     stz DPAGE
        lda DRUM+6
        cmp #1
        bne @s
        lda #FATS
        jsr four
        beq @turns
@s:     cpx #0
        bne @t
        jsr say
        .byte "TURN THE DRUM", 13, 0
        ldx #1
@t:     phx
        jsr pause
        bit NTO
        bpl @q
        jsr take
        stz NFREE
        bcs @q
        lda WHAT                ; (one who saves only waits for an answer to the last piece)
        cmp #2
        bne @a1
        lda FINAL
        beq @q
@a1:    lda #STILL
        jsr failed
@q:     plx
        bra @w
@turns: lda #6
        sta DPAGE
        ldy #3
@m:     lda DRUM,y
        cmp magic,y
        bne @new
        dey
        bpl @m
        lda #4
        sta DPAGE
        ldy #63
@a:     lda DRUM,y
        sta FAT,y
        dey
        bpl @a
        lda #5
        sta DPAGE
        ldy #63
@b:     lda DRUM,y
        sta FAT+64,y
        dey
        bpl @b
        lda #0
        jsr four
        bne mount
        lda #>DIR
        jsr fetched
        lda #4
        jsr four
        bne mount
        lda #>(DIR+256)
        jmp fetched
@new:   ldy #0
        tya
@z:     sta DIR,y
        sta DIR+256,y
        sta FAT,y
        iny
        bne @z
        lda #2
        sta FAT
        sta FAT+1
        sta FAT+2
        ldy #BLOCKS
@u:     sta FAT,y
        iny
        bpl @u
        ldx #7                  ; (the directory whole, sector by sector)
@d:     phx
        txa
        asl a
        asl a
        sta ENTRY
        jsr keepall
        plx
        cmp #0
        bne mount
        dex
        bpl @d
        rts
; the four sectors from A on are read; Z if that went well
four:   stz DPAGE
        sta DRUM+1
        stz DRUM+2
        lda #4
        sta DRUM+3
        lda #1
        sta DRUM
        bra ready
; what was read goes to page A of the memory
fetched: sta PTR+1
        stz PTR
        ldx #4
@p:     stx DPAGE
        ldy #63
@c:     lda DRUM,y
        sta (PTR),y
        dey
        bpl @c
        clc
        lda PTR
        adc #64
        sta PTR
        inx
        cpx #8
        bne @p
        rts

; how many blocks are free, on the screen
free:   lda #0
        ldy #BLOCKS-1
@l:     ldx FAT,y
        bne @n
        inc a
@n:     dey
        cpy #2
        bne @l
        jmp number

; ---- the drum ----------------------------------------------------------------------------------------------------------

; has BLOCK brought into the drum's pages. Z if it is there
fetch:  lda BLOCK
        cmp HELDB
        beq ready
        jsr start
; waits until the drum has done what it was told. Z if that went well, else A is STILL
ready:  stz DPAGE
@w:     lda DRUM+6
        cmp #1
        bne @s                  ; (somebody took it away)
        lda DRUM
        bne @w
        lda DRUM+4
        beq @r
@s:     stz HELDB
        lda #STILL
@r:     rts
; reads BLOCK, once the drum is free, and doesn't wait for it
start:  jsr ready
        lda BLOCK
        sta HELDB
        lda #1
; does A with BLOCK
go:     pha
        stz DPAGE
        stz DRUM+2
        lda BLOCK
        asl a
        asl a
        rol DRUM+2
        sta DRUM+1
        lda #4
gone:   sta DRUM+3
        pla
        sta DRUM
        rts

; the drum's four pages go to those that are sent, and those that came to the drum's
across: ldx #4
@p:     stx DPAGE
        stx NPAGE
        ldy #63
@c:     lda DRUM,y
        sta NET,y
        dey
        bpl @c
        inx
        cpx #8
        bne @p
        rts
back:   ldx #4
@p:     stx DPAGE
        txa
        and #3
        sta NPAGE
        ldy #63
@c:     lda NET,y
        sta DRUM,y
        dey
        bpl @c
        inx
        cpx #8
        bne @p
        rts

; ---- the cable ---------------------------------------------------------------------------------------------------------

; answers whoever asked with what is on the pages to be sent, A telling how many of them
answer: pha
        lda #4
        sta NPAGE
        lda #2
        sta NET
        lda NWHAT
        sta NET+1
        lda SEQ
        sta NET+2
        lda HOW
        sta NET+3
        lda COUNT
        sta NET+4
        lda SIZE
        sta NET+5
        lda SIZE+1
        sta NET+6
        lda #6
        sta TRY
@t:     lda FROM
        ora #$80
        sta NTO
        pla
        pha
        sta NWHAT
@w:     bit NTO
        bvs @w
        lda NTO
        and #$20
        bne @r
        lda NWHAT               ; at the same time as another, or it has no room: a while later, not the same for all
        and #3
        adc TRY
        tax
@p:     jsr pause
        dex
        bpl @p
        dec TRY
        bne @t
@r:     pla
        rts

pause:  phx                     ; a tenth of a second, or two
        ldx #0
@a:     nop
        nop
        dex
        bne @a
        plx
        rts

; ---- the screen --------------------------------------------------------------------------------------------------------

; is there one? It has its cursor where it was put
seek:   stz SCREEN
        ldx #2                  ; (twice: one that was just switched on may have missed the first)
@t:     lda #5
        sta COL
        ldy #0
@w:     dey
        bne @w
        dex
        bne @t
        lda COL
        cmp #5
        bne @r
        stz COL
        inc SCREEN
        lda #$0A
        sta INK
@r:     rts

; whom the request is from, the text behind the call, NAME
log:    lda FROM
        jsr number
        lda #' '
        jsr put
        pla
        sta TXT
        pla
        sta TXT+1
        jsr text
        ldx #0
@n:     lda NAME,x
        beq @e
        jsr put
        inx
        cpx #8
        bne @n
@e:     jsr newline
        bra resume
say:    pla
        sta TXT
        pla
        sta TXT+1
        jsr text
resume: lda TXT+1
        pha
        lda TXT
        pha
        rts
text:   inc TXT
        bne @k
        inc TXT+1
@k:     lda (TXT)
        beq @r
        jsr put
        bra text
@r:     rts
newline: lda #13
put:    pha
        lda SCREEN
        beq @no
@w:     bit COL
        bmi @w
        pla
        sta CH
        rts
@no:    pla
        rts
; A as a number
number: ldy #0
        ldx #'0'
@h:     cmp #100
        bcc @t
        sbc #100
        inx
        iny
        bra @h
@t:     cpy #0
        beq @u
        jsr digit
@u:     ldx #'0'
@v:     cmp #10
        bcc @w
        sbc #10
        inx
        iny
        bra @v
@w:     cpy #0
        beq @x
        jsr digit
@x:     ora #'0'
        bra put
digit:  pha
        txa
        jsr put
        pla
        rts

rti_:   rti

        .org $FFFA
        .word rti_, reset, rti_
