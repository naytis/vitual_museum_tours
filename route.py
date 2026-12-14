from collections import deque


def diagnose(halls, start, links):
    edges = {hall: [] for hall in halls}
    errors = [] if start in edges else ['start']
    for key, source, target in links:
        if source not in edges or target not in edges:
            errors.append('link:' + key)
        else:
            edges[source].append(target)
    seen = set()
    queue = deque([start] if start in edges else [])
    while queue:
        hall = queue.popleft()
        if hall not in seen:
            seen.add(hall)
            queue.extend(edges[hall])
    return errors + ['hall:' + hall for hall in halls if hall not in seen]
