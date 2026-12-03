class ConservarAdjunto:
    """CSRF inspecciona multipart. Conservar el cuerpo limitado para enviarlo a Spring."""
    def __init__(self,get_response):self.get_response=get_response
    def __call__(self,request):
        if request.path.startswith('/api/') and request.content_type=='multipart/form-data':
            _=request.body
        return self.get_response(request)
