const example = {
  "customer": {"name":"Alice Example","email":"alice@example.com","loyaltyLevel":"GOLD"},
  "property": {"id":"hotel-123","name":"The Example Grand","address":{"line1":"1 Example St","city":"Sampleville","country":"Neverland"}},
  "rooms": [{"type":"DELUXE","price":199.99,"guests":2},{"type":"STANDARD","price":129.0,"guests":1}],
  "checkin": "2026-05-01",
  "checkout": "2026-05-05",
  "metadata": {"source":"web","campaign":"spring-promo"}
};

function createNode(key, value) {
  const node = document.createElement('div');
  node.className = 'node';

  const id = 'chk_' + Math.random().toString(36).slice(2,9);
  const checkbox = document.createElement('input');
  checkbox.type = 'checkbox';
  checkbox.checked = true;
  checkbox.id = id;

  const label = document.createElement('label');
  label.htmlFor = id;
  label.textContent = key;

  // toggle for expand/collapse
  const toggle = document.createElement('button');
  toggle.className = 'toggle';
  toggle.textContent = '[-]';
  toggle.title = 'Collapse/Expand';
  toggle.style.marginRight = '6px';

  const header = document.createElement('div');
  header.className = 'node-header';
  header.appendChild(toggle);
  header.appendChild(checkbox);
  header.appendChild(label);
  node.appendChild(header);

  if (value && typeof value === 'object' && !Array.isArray(value)) {
    const childContainer = document.createElement('div');
    childContainer.className = 'child-container';
    for (const k of Object.keys(value)) {
      childContainer.appendChild(createNode(k, value[k]));
    }
    node.appendChild(childContainer);
    toggle.addEventListener('click', () => {
      if (childContainer.style.display === 'none') { childContainer.style.display = ''; toggle.textContent = '[-]'; }
      else { childContainer.style.display = 'none'; toggle.textContent = '[+]'; }
    });
  } else if (Array.isArray(value)) {
    const childContainer = document.createElement('div');
    childContainer.className = 'child-container';
    value.forEach((it, idx) => {
      childContainer.appendChild(createNode('['+idx+']', it));
    });
    node.appendChild(childContainer);
    toggle.addEventListener('click', () => {
      if (childContainer.style.display === 'none') { childContainer.style.display = ''; toggle.textContent = '[-]'; }
      else { childContainer.style.display = 'none'; toggle.textContent = '[+]'; }
    });
  } else {
    const span = document.createElement('span');
    span.className = 'leaf-value';
    span.style.marginLeft = '8px';
    const rawText = JSON.stringify(value);
    if (rawText.length > 80) {
      const preview = document.createElement('span');
      preview.textContent = rawText.slice(0,80) + '...';
      preview.className = 'preview';
      const more = document.createElement('button');
      more.className = 'view-more';
      more.textContent = 'View more';
      more.addEventListener('click', () => {
        if (preview.textContent.endsWith('...')) { preview.textContent = rawText; more.textContent = 'View less'; }
        else { preview.textContent = rawText.slice(0,80) + '...'; more.textContent = 'View more'; }
      });
      span.appendChild(preview);
      span.appendChild(more);
    } else {
      span.textContent = rawText;
    }
    node.appendChild(span);
    // toggle simply hides/shows value
    toggle.addEventListener('click', () => {
      const v = node.querySelector('.leaf-value');
      if (!v) return;
      if (v.style.display === 'none') { v.style.display = ''; toggle.textContent = '[-]'; }
      else { v.style.display = 'none'; toggle.textContent = '[+]'; }
    });
  }

  return node;
}

function buildTree(obj) {
  const container = document.getElementById('treeContainer');
  container.innerHTML = '';
  for (const k of Object.keys(obj)) {
    container.appendChild(createNode(k, obj[k]));
  }
}

function collectSelected(container) {
  function traverse(node) {
    const header = node.querySelector('.node-header');
    if (!header) return undefined;
    const checkbox = header.querySelector('input[type=checkbox]');
    if (checkbox && !checkbox.checked) return undefined;
    const childContainer = node.querySelector('.child-container');
    if (childContainer) {
      const picked = {};
      const subnodes = Array.from(childContainer.children).filter(n => n.classList && n.classList.contains('node'));
      for (const sn of subnodes) {
        const key = sn.querySelector('label').textContent;
        const val = traverse(sn);
        if (val !== undefined) picked[key] = val;
      }
      return picked;
    } else {
      const leaf = node.querySelector('.leaf-value');
      if (!leaf) return undefined;
      const raw = leaf.textContent || null;
      try { return JSON.parse(raw); } catch(e) { return raw; }
    }
  }

  const out = {};
  const topNodes = Array.from(container.children).filter(n => n.classList && n.classList.contains('node'));
  topNodes.forEach(n => {
    const label = n.querySelector('label').textContent;
    const val = traverse(n);
    if (val !== undefined) out[label] = val;
  });
  return out;
}

document.getElementById('loadExample').addEventListener('click', () => {
  document.getElementById('jsonInput').value = JSON.stringify(example, null, 2);
});

document.getElementById('renderTree').addEventListener('click', () => {
  try {
    const txt = document.getElementById('jsonInput').value;
    const obj = JSON.parse(txt);
    buildTree(obj);
    document.getElementById('result').textContent = '';
  } catch (e) {
    document.getElementById('result').textContent = 'Invalid JSON: ' + e.message;
  }
});

document.getElementById('sendSelected').addEventListener('click', async () => {
  const container = document.getElementById('treeContainer');
  const filtered = collectSelected(container);
  document.getElementById('result').textContent = 'Sending: ' + JSON.stringify(filtered, null, 2);
  try {
    const resp = await fetch('/api/bookings', { method: 'POST', headers: {'Content-Type':'application/json'}, body: JSON.stringify(filtered) });
    const json = await resp.json();
    document.getElementById('result').textContent = 'Response: ' + JSON.stringify(json, null, 2);
  } catch (e) {
    document.getElementById('result').textContent = 'Error sending: ' + e.message;
  }
});

