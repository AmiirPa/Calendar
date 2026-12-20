#!/bin/bash
# solve ArvanCloud JS cookie challenge for calendar.ut.ac.ir then download URL $1 to $2
J=cj.txt; U="$1"; O="$2"; A="Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/120 Safari/537.36"
curl -sL -m 40 -A "$A" -b $J -c $J -o "$O" "$U"
if head -c 20 "$O" | grep -q "<!DOCTYPE"; then
  v=$(grep -o "'value_v1': eval(\"[^\"]*\")" "$O" | sed "s/'value_v1': eval(\"//; s/\")$//")
  w=$(grep -o "'value': eval(\"[^\"]*\")" "$O" | sed "s/'value': eval(\"//; s/\")$//")
  h1=$(node -e "console.log(encodeURIComponent(eval(process.argv[1])))" "$v")
  h2=$(node -e "console.log(encodeURIComponent(eval(process.argv[1])))" "$w")
  printf "calendar.ut.ac.ir\tFALSE\t/\tFALSE\t0\t__arcsjs\t$h1\n.ut.ac.ir\tTRUE\t/\tFALSE\t0\t__arcsjs\t$h1\n.ut.ac.ir\tTRUE\t/\tFALSE\t0\t__arcsjsc\t$h2\n" >> $J
  sleep 3
  curl -sL -m 60 -A "$A" -b $J -c $J -o "$O" "$U"
fi
file "$O"
