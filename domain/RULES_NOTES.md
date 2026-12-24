Rules taken from the owner's confirmed list. Interpreted (please confirm):
1. Ace is the highest card.
2. Bidding starts with the player after the dealer; the dealer rotates each round; teams are seats 0+2 vs 1+3.
3. The bidder leads the first trick; the trick winner leads the next.
4. Double flow: after bidding, the opponents are asked in turn, the first Double ends their round, then the bidder may Redouble. Nothing after.
   The X DOUBLE during the auction (his 6:06 rule) closes the auction at once: the bidding stops on the spot, the call
   counts as doubled, and the bidder still gets the Redouble step before play. A double said through the partner's
   YES answer does not close the auction: that question is asked by the player whose turn it still is.
5. Massive: bid level >= 2, opponents take >= (6+N) tricks: opponents get tricks x multiplier. With no Double the multiplier is 1 (same as a normal failure). Bidder always gets -(6+N) x multiplier.
6. Kabout (13 tricks) scores like any bid: +13 x multiplier on success, no extra bonus.
7. Match end: a team at +target wins first; otherwise a team at -target loses.
8. All four pass = redeal with the next dealer.

## v4 additions (Dakek, Helper, reveal) - interpreted from the owner's voice notes, please confirm
Points: A=4, K=3, Q=2, J=1 (whole 13-card hand).
9. Dakek: exactly 4 points. Optional announcement (button in the bidding popup). Information only, restricts nobody.
10. Red Dakek: 1 to 3 points. Shown automatically next to the player's name. Zero Dakek: 0 points, also shown.
11. Opponents of a Red Dakek player cannot call normally: they must call 5 Suns (level 5 no-trump), or any 6 (any suit or Suns), or Kabout (13). 5 in a suit is not allowed.
12. Opponents of a Zero Dakek player can only call Kabout (13).
13. The partner of a Dakek player may call normally but only from level 2 (8 tricks), not level 1. This applies to a
    real Red or Zero Dakek partner only (his 6:03 rule): a plain "Just Dakek" announcement is information and never
    restricts the partner, who may call 1 in any suit or anything that outranks the current call.
14. If the winning call is 5 Suns, the caller picks 2 full suits of the partner's hand and sees them. If the call is Kabout against a Zero Dakek player, the caller picks 3 suits. Skipping is allowed. Done before the double step.
15. Helper / Just in (said instead of a plain pass, only when the partner holds the current highest call). Counts are cards in the CALLER's suit (the suit the partner called). A master is one of those cards being an honor (A, K, Q or J) of THAT suit only; an honor in another suit does not count. Latest wording, 5 Dec 3:24 PM:
   - 3 or more cards in the caller's suit including a master: HELPER.
   - exactly 2 cards in that suit with a master: JUST IN HELPER.
   - exactly 2 cards in that suit and no master: JUST IN.
   - a single card that is a master: JUST IN. Anything else: normal pass. No signal against a no-trump call.
   - Bots and the partner do it automatically. For the human, only the matching button is enabled.
   - The answer is always judged on the PARTNER's own call. If the human called clubs and an opponent overcalls
     diamonds, the partner still answers on clubs: a master in the opponent's suit never makes it HELPER.
   - FIRST HELPER (his 5 Dec 4:57 rule): before anybody has called, the human's HELPER button is enabled whatever his
     hand. Pressing it means "partner, call the suit where I hold 4 or 5 cards including a master". The signal shows a
     bubble, ends the human's turn and leaves no badge. The partner bot then looks at the HUMAN's hand, picks the best
     such suit (most cards, then the highest master) and calls it at a level its own points support (at least 1). If no
     suit in the human's hand qualifies, the partner passes.
   - JUST IN is a hint: it does not give up the turn, and its badge stays on the seat for the rest of the auction (rule 24).
     HELPER (or PASS) ends the turn.
     JUST IN then HELPER is the human's "Just in Helper" answer; JUST IN then PASS is plain Just in. Same for JUST DAKEK: a bubble only.
   - When the partner answered JUST IN HELPER, the caller bot's FIRST lead in the called suit is its smallest card, so the
     partner's master wins that trick; its high cards come afterwards. Plain JUST IN and plain HELPER keep the normal lead.
   - The word HELPER never appears on a bid bubble: HELPER and JUST IN on the table come from this rule only.
16. Hand display order: spades, hearts, diamonds, clubs, high to low.
17. Bots: play the highest card that can win when the partner is not already winning (cheapest winner only when last to play); go over a weak partner card when an opponent still plays after; never lead a plain suit an opponent has already shown void in (it was discarded on).
18. Round end: the score is applied and the next round dealt at once, with no round-end message and no pause. The match-end panel stays.
19. A bot never raises its own call: while its own bid is still the highest, its turn is a pass. It may only overcall
    once somebody else has raised above it. Overcalling above an OPPONENT stays fully legal, including the same level
    in a stronger strain (2 clubs -> 2 spades over an opponent's call).
20. Every call on screen shows its suit as a coloured glyph on a white chip: hearts and diamonds red, spades and clubs
    black. One helper (SuitChip / CallLabel) is used by the bubbles, the current-call line, the contract line, the
    doubling panel and the history.
21. Massive rule is unchanged and still unresolved.

## v4j additions (his voice notes, 5 Dec 5:21 PM) - interpreted, please confirm
22. Caller's partner on the called suit: when the caller leads the called suit (the trump), its partner plays its
    HIGHEST card of that suit. It never ducks the trick and never leaves it to the last player. Opponents of the
    caller are not affected and still keep their high cards.
23. Trump drawing: the declaring side pulls trumps only while at least one opponent still holds one. Once both
    opponents are out of trumps the bot stops pulling, so it never takes the partner's trumps (the 3-trump-lead
    cap stays). Only the opponents' trumps count; the partner's own trumps are never a reason to lead one, and once
    both opponents are out it leads a plain suit whenever it has one instead of a trump.
24. Auction marks: during the auction only, every seat keeps the last call it made next to it, and a seat that said
    JUST IN keeps a JUST IN badge. PASS and the Double answers show on top for a moment. The moment the auction ends
    (reveal, doubling or play) the whole row is cleared and the round starts with a clean table.
    The "Current:" line and the bidder badge are written from the same two fields (the high call and its bidder seat),
    so they can never name different seats, and a call badge can only come from the seat that actually made that call:
    the only things drawn on top of the calls are PASS, DOUBLE, DOUBLE?, YES, NO and the Just Dakek hint.
25. HELPER is always live on the human's bidding turn, whatever his hand and whoever holds the call (his 5 Dec 5:47
    request). What it means depends on the table: nobody has called -> first helper; the partner holds the call -> the
    normal Helper / Just in Helper answer; an opponent holds the call -> a plain HELPER announcement (bubble, the turn
    ends), and the partner bot reads it as "I hold help in the called suit" and answers with its own longest suit at the level
    its own hand justifies (rule 30). The button is not offered while the confirm seat has to CONFIRM or raise.
26. X DOUBLE is live for the whole auction, exactly like HELPER (his 5 Dec 6:27 rule): no gate on the turn, on whose
    call it is, on hand contents, or on the auction state (the confirm step does not block it). Pressing it doubles the
    contract and closes the auction at once; the bidder keeps the redouble step, and scoring uses the multiplier
    (Double x2, Redouble x4). With no call on the table there is nothing to double, so the press leaves the round alone.
27. A YES to a partner's "double?" is the same path as X DOUBLE: the double is credited to the seat that ASKED, the
    auction closes at once and the contract is doubled. The DOUBLE marker on the table is read from the round
    (bidDouble + multiplier), never from a hand-written bubble, so it sits on the asking seat in every phase, and it
    reads DOUBLE x2 / DOUBLE x4. A NO leaves the call alone and the auction runs on.
28. The X DOUBLE press always lands (his 5 Dec 9:09 report): Round.forceDouble sets the double and closes the auction
    with no turn gate, no team gate and no "already doubled" gate, so a press can never be swallowed. A press that is
    refused for a real reason says why on his seat (NO CALL TO DOUBLE / YOUR PARTNER'S CALL / CANNOT DOUBLE); it is
    never silent. The right-column DOUBLE asks the partner and answers with YES or NO the same way.
29. Between rounds the next deal is automatic, exactly as before: no round result panel (his 9:08 decision). The only
    end screen is the winner screen (YOU WON / YOU LOST, final score, MENU, لعبة جديدة). A finished round that somehow
    has no next deal still shows a NEXT ROUND button, but in normal play that state is never published.
30. The HELPER answer is the partner's OWN bid, never a bid built to beat the call (his 5 Dec 9:43 rule). After HELPER
    (or JUST IN HELPER) the partner names its own LONGEST suit - the opponents' call and their suit never enter the
    strain choice - and the level comes strictly from that hand's own points and length in that suit by the table in
    levelFor. If that level is 0, or the resulting call does not beat the current high call, the partner PASSES. It never
    climbs a level just to stay in the auction. FIRST HELPER keeps its own suit choice (the suit the human's hand asks
    for, firstHelperSuit) and applies the same level rule to the partner's hand in that suit.
31. The RED Dakek block lifts (his 6 Dec rule). While a RED seat (1-3 points) sits on the opponents' side, our side may
    only call 5 SUN or 6 and up, and the red seat's partner may call from 2 up but never 1. The block lifts for the rest
    of the auction the moment the red seat or its partner calls 2 or higher: from then on its opponents bid normally
    (2 in a higher suit than the table's call, 3, 4, and so on). A 1-level call from the red side does not lift it. The
    red seat itself is never restricted, JUST DAKEK stays information only, and Dakek Zero is untouched (13 only).
