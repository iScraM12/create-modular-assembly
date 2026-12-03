// Create: Modular Assembly - KubeJS smoke test script (copy to run/kubejs/server_scripts/, see tools/smoke/m12-kubejs.txt).
// Written with the help of Claude, an AI assistant by Anthropic.

// Pressing steps get the word "squash" instead of "press".
ModularAssemblyEvents.stepTypes(event => {
  event.word('create:pressing', 'squash')
})

ModularAssemblyEvents.route(event => {
  console.info(`MA-TEST route kind=${event.kind} item=${event.item.id} address=${event.address} station=${event.station}`)
  console.info(`MA-TEST helpers stationAddress=${ModularAssembly.stationAddress(event.level, event.pos)} nextStep=${ModularAssembly.nextStep(event.item)} addressAt=${ModularAssembly.addressAt(event.level, event.pos, event.item)}`)
  console.info(`MA-TEST helpers recipeSteps=${ModularAssembly.recipeSteps('create:sequenced_assembly/sturdy_sheet')} firstSteps=${ModularAssembly.firstSteps(Item.of('create:golden_sheet'))}`)
  // Finished products go to kjs/output/<item>.
  if (event.kind == 'output') {
    event.address = 'kjs/' + event.address
  }
  // A station named "hold" never sends anything.
  if (event.station == 'hold') {
    event.cancel()
  }
})
