// Create: Modular Assembly - example KubeJS server script. Put it in kubejs/server_scripts/ and run /reload.
// Written with the help of Claude, an AI assistant by Anthropic.
// Everything that changes routing is commented out; uncomment what you want to try.

// Name steps of a recipe type in code, like a datapack step type file (runs on every /reload).
ModularAssemblyEvents.stepTypes(event => {
  // event.word('create:pressing', 'squash')              // pressing steps get the address "squash"
  // event.ingredient('create:filling', false)            // filling steps get one address for every fluid: "fill"
  // event.machine('createaddition:rolling', 'createaddition:rolling_mill') // clicking with this item sets the station
})

// Runs right before an Assembly Packager packs an item.
ModularAssemblyEvents.route(event => {
  console.info(`Modular Assembly: ${event.item.id} (${event.kind}) from ${event.station || 'start/exit'} to ${event.address}`)

  // event.kind is 'step', 'output', 'scrap', 'start' or 'unknown'.
  // if (event.kind == 'output') event.address = 'storage/' + event.item.id.split(':')[1]
  // if (event.kind == 'scrap') event.cancel()            // keep scrap on the station's Depot

  // Helpers:
  // ModularAssembly.nextStep(event.item)                 // automatic address of its next step, or null
  // ModularAssembly.firstSteps(Item.of('create:golden_sheet')) // first steps of the recipes a base item starts
  // ModularAssembly.recipeSteps('create:sequenced_assembly/precision_mechanism')
  // ModularAssembly.stationAddress(event.level, event.pos) // the address this packager serves
  // ModularAssembly.addressAt(event.level, event.pos, event.item) // where it sends the item's next step (with its book)
})
