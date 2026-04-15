using Microsoft.AspNetCore.Http;
using System.ComponentModel.DataAnnotations;

namespace AudioConverter.API.Models
{
    public class AudioMcuCompressRequest
    {
        [Required]
        public IFormFile File { get; set; } = null!;
    }
}
