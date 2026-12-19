#!/bin/sh
# usage: keys.sh <serial> "d115 w300 u115 ..."   d=down u=up w=wait(ms); keys 114 vol-down, 115 vol-up, 116 power
serial=$1
{
echo '{"id":1,"command":"register","name":"FV test keys","vid":6353,"pid":11330,"bus":"usb","configuration":[{"type":100,"data":[1]},{"type":101,"data":[114,115,116]}]}'
echo '{"id":1,"command":"delay","duration":3500}'
for op in $2; do
  n=${op#?}
  case $op in
    d*) echo "{\"id\":1,\"command\":\"inject\",\"events\":[1,$n,1,0,0,0]}";;
    u*) echo "{\"id\":1,\"command\":\"inject\",\"events\":[1,$n,0,0,0,0]}";;
    w*) echo "{\"id\":1,\"command\":\"delay\",\"duration\":$n}";;
  esac
done
echo '{"id":1,"command":"delay","duration":400}'
} | adb -s "$serial" shell uinput - 2>&1
